package dao;

import model.Claim;
import util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * 认领申请表 DAO：认领流转的核心事务逻辑。
 *
 * 并发与权限约定（对应 BUG-02 / BUG-03）：
 * 1. 三条流转路径（提交 / 撤销 / 审核）统一加锁顺序：先锁物品行，再锁申请行，
 *    全部使用 {@code SELECT ... FOR UPDATE}，避免死锁与状态失联；
 * 2. 所有状态更新都带状态守卫（{@code WHERE ... AND status='PENDING'}），
 *    并且必须校验受影响行数等于 1，否则整个事务回滚；
 * 3. 通过审核时物品 CLAIMING → RESOLVED 的更新同样必须成功；
 * 4. 撤销不再物理删除，而是置为 CANCELLED，保留审计痕迹；
 * 5. 每个业务方法都接收操作者 actorId，并在同一事务内通过 {@link Auth}
 *    重新校验角色、账号状态与物品归属——权限不再只停留在 UI 层；
 * 6. 关键操作日志与业务写在同一事务内，避免"业务成功但日志丢失"。
 */
public class ClaimDAO {

    /** 连表基础 SQL：申请人姓名 / 物品标题 / 物品类型 */
    private static final String BASE_SQL =
            "SELECT cl.*, COALESCE(NULLIF(u.real_name,''), u.username) AS uname, "
          + "i.title AS ititle, i.type AS itype "
          + "FROM claim cl JOIN user u ON cl.claimant_id = u.id "
          + "JOIN item i ON cl.item_id = i.id ";

    private Claim mapRow(ResultSet rs) throws SQLException {
        Claim cl = new Claim();
        cl.setId(rs.getInt("id"));
        cl.setItemId(rs.getInt("item_id"));
        cl.setItemTitle(rs.getString("ititle"));
        cl.setItemType(rs.getString("itype"));
        cl.setClaimantId(rs.getInt("claimant_id"));
        cl.setClaimantName(rs.getString("uname"));
        cl.setContact(rs.getString("contact"));
        cl.setProof(rs.getString("proof"));
        cl.setStatus(rs.getString("status"));
        Timestamp ct = rs.getTimestamp("created_at");
        cl.setCreatedAt(ct == null ? null : ct.toLocalDateTime());
        Timestamp ht = rs.getTimestamp("handled_at");
        cl.setHandledAt(ht == null ? null : ht.toLocalDateTime());
        return cl;
    }

    private List<Claim> query(String sql, Object... params) throws SQLException {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            try (ResultSet rs = ps.executeQuery()) {
                List<Claim> list = new ArrayList<>();
                while (rs.next()) list.add(mapRow(rs));
                return list;
            }
        }
    }

    /* ======================= 提交申请 ======================= */

    /**
     * 提交认领申请（同一事务）：
     * 1. 锁定物品行（FOR UPDATE），同一物品的并发申请在此串行化；
     * 2. 校验操作者账号有效、不是自己发布的、物品类型必须是 FOUND（拾物招领）；
     * 3. 校验物品状态为 OPEN / CLAIMING（认领中允许其他人继续申请）；
     * 4. 校验同一用户对该物品无未处理申请；
     * 5. 插入申请 + 物品状态置 CLAIMING（带状态守卫并校验受影响行数）；
     * 6. 同一事务写入操作日志。
     *
     * @param actorId 实际操作者，必须与 cl.claimantId 一致
     */
    public Result insert(Claim cl, int actorId) throws SQLException {
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);

            String role = Auth.role(c, actorId);
            if (role == null || cl.getClaimantId() != actorId) {
                c.rollback();
                return Result.of(Result.Code.FORBIDDEN);
            }

            String type, status, title;
            int publisherId;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT type, status, publisher_id, title FROM item WHERE id=? FOR UPDATE")) {
                ps.setInt(1, cl.getItemId());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) { c.rollback(); return Result.of(Result.Code.NOT_FOUND); }
                    type = rs.getString("type");
                    status = rs.getString("status");
                    publisherId = rs.getInt("publisher_id");
                    title = rs.getString("title");
                }
            }

            if (publisherId == actorId) {
                c.rollback();
                return Result.of(Result.Code.FORBIDDEN);          // 不能认领自己发布的物品
            }
            if (!"FOUND".equals(type)) {
                c.rollback();
                return Result.of(Result.Code.INVALID);           // 只有拾物招领可以被认领
            }
            if (!"OPEN".equals(status) && !"CLAIMING".equals(status)) {
                c.rollback();
                return Result.of(Result.Code.STATE_CHANGED);     // 已下架 / 已找回
            }

            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM claim WHERE item_id=? AND claimant_id=? AND status='PENDING'")) {
                ps.setInt(1, cl.getItemId());
                ps.setInt(2, actorId);
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    if (rs.getInt(1) > 0) {
                        c.rollback();
                        return Result.of(Result.Code.DUPLICATE);
                    }
                }
            }

            int inserted;
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO claim(item_id, claimant_id, contact, proof) VALUES (?,?,?,?)")) {
                ps.setInt(1, cl.getItemId());
                ps.setInt(2, actorId);
                ps.setString(3, cl.getContact());
                ps.setString(4, cl.getProof());
                inserted = ps.executeUpdate();
            }
            if (inserted != 1) {
                c.rollback();
                return Result.of(Result.Code.INVALID);
            }

            // 状态守卫：物品必须仍处于 OPEN / CLAIMING
            int moved = update(c,
                    "UPDATE item SET status='CLAIMING' WHERE id=? AND status IN ('OPEN','CLAIMING')",
                    cl.getItemId());
            if (moved != 1) {
                c.rollback();
                return Result.of(Result.Code.STATE_CHANGED);
            }

            LogDAO.insert(c, actorId, "申请认领【" + title + "】");

            c.commit();
            return Result.ok();
        } catch (SQLException e) {
            DBUtil.rollback(c);
            throw e;
        } finally {
            DBUtil.closeQuietly(c);
        }
    }

    /* ======================= 撤销申请 ======================= */

    /**
     * 认领人撤销自己的待处理申请（事务）。
     * 记录保留并置为 CANCELLED（不再物理删除，便于审计）；
     * 若物品处于 CLAIMING 且已无其余 PENDING 申请，则回到 OPEN。
     *
     * @param actorId 实际操作者，必须是该申请的申请人
     */
    public Result withdraw(int claimId, int actorId) throws SQLException {
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);

            Integer itemId = plainItemIdOf(c, claimId);
            if (itemId == null) { c.rollback(); return Result.of(Result.Code.NOT_FOUND); }

            // 统一加锁顺序：先物品，后申请
            String title;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT title FROM item WHERE id=? FOR UPDATE")) {
                ps.setInt(1, itemId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) { c.rollback(); return Result.of(Result.Code.NOT_FOUND); }
                    title = rs.getString(1);
                }
            }

            String role = Auth.role(c, actorId);
            if (role == null) { c.rollback(); return Result.of(Result.Code.FORBIDDEN); }

            int claimantId;
            String status;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT claimant_id, status FROM claim WHERE id=? FOR UPDATE")) {
                ps.setInt(1, claimId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) { c.rollback(); return Result.of(Result.Code.NOT_FOUND); }
                    claimantId = rs.getInt(1);
                    status = rs.getString(2);
                }
            }
            if (claimantId != actorId) {
                c.rollback();
                return Result.of(Result.Code.FORBIDDEN);           // 只能撤销自己的申请
            }
            if (!"PENDING".equals(status)) {
                c.rollback();
                return Result.of(Result.Code.STATE_CHANGED);      // 已被处理，无法撤销
            }

            int cancelled = update(c,
                    "UPDATE claim SET status='CANCELLED', handled_at=NOW() "
                  + "WHERE id=? AND status='PENDING'", claimId);
            if (cancelled != 1) {
                c.rollback();
                return Result.of(Result.Code.STATE_CHANGED);
            }

            // 没有其余待处理申请时，物品回到待认领
            update(c, "UPDATE item SET status='OPEN' WHERE id=? AND status='CLAIMING' "
                    + "AND NOT EXISTS (SELECT 1 FROM claim WHERE item_id=? AND status='PENDING')",
                    itemId, itemId);

            LogDAO.insert(c, actorId, "撤销认领申请【" + title + "】");

            c.commit();
            return Result.ok();
        } catch (SQLException e) {
            DBUtil.rollback(c);
            throw e;
        } finally {
            DBUtil.closeQuietly(c);
        }
    }

    /* ======================= 审核 ======================= */

    /**
     * 发布者 / 管理员处理认领申请（事务，认领闭环核心）：
     * 通过 → 该申请置 APPROVED，同物品其余 PENDING 置 REJECTED，物品 CLAIMING → RESOLVED；
     * 拒绝 → 该申请置 REJECTED，物品若为 CLAIMING 且无其余 PENDING 则回到 OPEN。
     *
     * @param actorId 操作者，必须是物品发布者或管理员（在事务内重新校验）
     */
    public Result handle(int claimId, boolean approve, int actorId) throws SQLException {
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);

            Integer itemId = plainItemIdOf(c, claimId);
            if (itemId == null) { c.rollback(); return Result.of(Result.Code.NOT_FOUND); }

            // 统一加锁顺序：先物品，后申请
            int publisherId;
            String itemStatus, title;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT publisher_id, status, title FROM item WHERE id=? FOR UPDATE")) {
                ps.setInt(1, itemId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) { c.rollback(); return Result.of(Result.Code.NOT_FOUND); }
                    publisherId = rs.getInt(1);
                    itemStatus = rs.getString(2);
                    title = rs.getString(3);
                }
            }

            String role = Auth.role(c, actorId);
            if (!Auth.canManage(role, actorId, publisherId)) {
                c.rollback();
                return Result.of(Result.Code.FORBIDDEN);
            }

            int claimantId;
            String status;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT claimant_id, status FROM claim WHERE id=? FOR UPDATE")) {
                ps.setInt(1, claimId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) { c.rollback(); return Result.of(Result.Code.NOT_FOUND); }
                    claimantId = rs.getInt(1);
                    status = rs.getString(2);
                }
            }
            if (!"PENDING".equals(status)) {
                c.rollback();
                return Result.of(Result.Code.STATE_CHANGED);      // 已被处理或已撤销
            }
            if (!"CLAIMING".equals(itemStatus)) {
                c.rollback();
                return Result.of(Result.Code.STATE_CHANGED);      // 物品已下架 / 已找回
            }

            int affected = update(c,
                    "UPDATE claim SET status=?, handled_at=NOW() WHERE id=? AND status='PENDING'",
                    approve ? "APPROVED" : "REJECTED", claimId);
            if (affected != 1) {
                c.rollback();
                return Result.of(Result.Code.STATE_CHANGED);
            }

            if (approve) {
                // 其余待处理申请自动拒绝
                update(c, "UPDATE claim SET status='REJECTED', handled_at=NOW() "
                        + "WHERE item_id=? AND status='PENDING' AND id<>?", itemId, claimId);
                // 物品必须成功转为已找回，否则整笔回滚（杜绝两条 APPROVED 并存）
                int moved = update(c,
                        "UPDATE item SET status='RESOLVED' WHERE id=? AND status='CLAIMING'", itemId);
                if (moved != 1) {
                    c.rollback();
                    return Result.of(Result.Code.STATE_CHANGED);
                }
            } else {
                update(c, "UPDATE item SET status='OPEN' WHERE id=? AND status='CLAIMING' "
                        + "AND NOT EXISTS (SELECT 1 FROM claim WHERE item_id=? AND status='PENDING')",
                        itemId, itemId);
            }

            LogDAO.insert(c, actorId, (approve ? "通过认领申请【" : "拒绝认领申请【") + title
                    + "】 - 申请人：" + claimantName(c, claimantId));

            c.commit();
            return Result.ok();
        } catch (SQLException e) {
            DBUtil.rollback(c);
            throw e;
        } finally {
            DBUtil.closeQuietly(c);
        }
    }

    /* ======================= 内部工具 ======================= */

    /** 不加锁读取申请所属物品（仅用于确定加锁顺序） */
    private Integer plainItemIdOf(Connection c, int claimId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT item_id FROM claim WHERE id=?")) {
            ps.setInt(1, claimId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getInt(1) : null;
            }
        }
    }

    private String claimantName(Connection c, int claimantId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COALESCE(NULLIF(real_name,''), username) FROM user WHERE id=?")) {
            ps.setInt(1, claimantId);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : "未知用户";
            }
        }
    }

    /** 执行更新并返回受影响行数（调用方必须校验） */
    private int update(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            return ps.executeUpdate();
        }
    }

    /* ======================= 查询 ======================= */

    /** 该用户对该物品是否已有待处理申请（防重复提交） */
    public boolean existsPending(int itemId, int claimantId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM claim WHERE item_id=? AND claimant_id=? AND status='PENDING'";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, itemId);
            ps.setInt(2, claimantId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    /** 某物品收到的全部认领申请（发布者管理用） */
    public List<Claim> findByItem(int itemId) throws SQLException {
        return query(BASE_SQL + " WHERE cl.item_id=? ORDER BY cl.created_at DESC, cl.id DESC", itemId);
    }

    /** 我提交的认领申请 */
    public List<Claim> findByClaimant(int claimantId) throws SQLException {
        return query(BASE_SQL + " WHERE cl.claimant_id=? ORDER BY cl.created_at DESC, cl.id DESC",
                claimantId);
    }

    /** 我发布的物品收到的认领申请 */
    public List<Claim> findByPublisher(int publisherId) throws SQLException {
        return query(BASE_SQL + " WHERE i.publisher_id=? ORDER BY cl.created_at DESC, cl.id DESC",
                publisherId);
    }

    public int countAll() throws SQLException {
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM claim")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    public int countPending() throws SQLException {
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM claim WHERE status='PENDING'")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
