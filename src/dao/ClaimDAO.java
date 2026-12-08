package dao;

import model.Claim;
import util.DBUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** 认领申请表 DAO：包含认领流转的核心事务逻辑 */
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

    /**
     * 提交认领申请（同一事务）：
     * 1. 锁定物品行（FOR UPDATE），同一物品的并发申请在此串行化；
     * 2. 校验：物品存在、不是自己发布的、状态为 OPEN/CLAIMING；
     * 3. 校验：同一用户对该物品无未处理申请（事务内复查，杜绝并发重复提交）；
     * 4. 插入申请 + 物品状态置 CLAIMING。
     *
     * @return false 表示物品已删除 / 已下架或已找回 / 重复申请 / 不能认领自己发布的物品
     */
    public boolean insert(Claim cl) throws SQLException {
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);
            String status;
            int publisherId;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT status, publisher_id FROM item WHERE id=? FOR UPDATE")) {
                ps.setInt(1, cl.getItemId());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) { c.rollback(); return false; }
                    status = rs.getString("status");
                    publisherId = rs.getInt("publisher_id");
                }
            }
            if (publisherId == cl.getClaimantId()
                    || (!"OPEN".equals(status) && !"CLAIMING".equals(status))) {
                c.rollback();
                return false;
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT COUNT(*) FROM claim WHERE item_id=? AND claimant_id=? AND status='PENDING'")) {
                ps.setInt(1, cl.getItemId());
                ps.setInt(2, cl.getClaimantId());
                try (ResultSet rs = ps.executeQuery()) {
                    rs.next();
                    if (rs.getInt(1) > 0) { c.rollback(); return false; }
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "INSERT INTO claim(item_id, claimant_id, contact, proof) VALUES (?,?,?,?)")) {
                ps.setInt(1, cl.getItemId());
                ps.setInt(2, cl.getClaimantId());
                ps.setString(3, cl.getContact());
                ps.setString(4, cl.getProof());
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE item SET status='CLAIMING' WHERE id=?")) {
                ps.setInt(1, cl.getItemId());
                ps.executeUpdate();
            }
            c.commit();
            return true;
        } catch (SQLException e) {
            DBUtil.rollback(c);
            throw e;
        } finally {
            closeQuietly(c);
        }
    }

    /**
     * 认领人撤销自己的待处理申请（事务）：
     * 仅删除本人 PENDING 的申请；若物品处于 CLAIMING 且已无其余 PENDING，则回到 OPEN。
     */
    public boolean withdraw(int claimId, int claimantId) throws SQLException {
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);
            int itemId;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT item_id FROM claim WHERE id=? AND claimant_id=? AND status='PENDING'")) {
                ps.setInt(1, claimId);
                ps.setInt(2, claimantId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) { c.rollback(); return false; }
                    itemId = rs.getInt(1);
                }
            }
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM claim WHERE id=?")) {
                ps.setInt(1, claimId);
                ps.executeUpdate();
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE item SET status='OPEN' WHERE id=? AND status='CLAIMING' "
                  + "AND NOT EXISTS (SELECT 1 FROM claim WHERE item_id=? AND status='PENDING')")) {
                ps.setInt(1, itemId);
                ps.setInt(2, itemId);
                ps.executeUpdate();
            }
            c.commit();
            return true;
        } catch (SQLException e) {
            DBUtil.rollback(c);
            throw e;
        } finally {
            closeQuietly(c);
        }
    }

    /**
     * 发布者处理认领申请（事务，认领闭环核心）：
     * 通过 → 该申请置 APPROVED，同物品其余 PENDING 置 REJECTED，物品置 RESOLVED；
     * 拒绝 → 该申请置 REJECTED，物品若为 CLAIMING 且无其余 PENDING 则回到 OPEN。
     */
    public boolean handle(int claimId, boolean approve) throws SQLException {
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);
            int itemId;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT item_id FROM claim WHERE id=? AND status='PENDING'")) {
                ps.setInt(1, claimId);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) { c.rollback(); return false; }
                    itemId = rs.getInt(1);
                }
            }
            if (approve) {
                exec(c, "UPDATE claim SET status='APPROVED', handled_at=NOW() WHERE id=?", claimId);
                exec(c, "UPDATE claim SET status='REJECTED', handled_at=NOW() "
                      + "WHERE item_id=? AND status='PENDING' AND id<>?", itemId, claimId);
                exec(c, "UPDATE item SET status='RESOLVED' WHERE id=? AND status='CLAIMING'", itemId);
            } else {
                exec(c, "UPDATE claim SET status='REJECTED', handled_at=NOW() WHERE id=?", claimId);
                exec(c, "UPDATE item SET status='OPEN' WHERE id=? AND status='CLAIMING' "
                      + "AND NOT EXISTS (SELECT 1 FROM claim WHERE item_id=? AND status='PENDING')",
                        itemId, itemId);
            }
            c.commit();
            return true;
        } catch (SQLException e) {
            DBUtil.rollback(c);
            throw e;
        } finally {
            closeQuietly(c);
        }
    }

    private void exec(Connection c, String sql, Object... params) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(sql)) {
            for (int i = 0; i < params.length; i++) ps.setObject(i + 1, params[i]);
            ps.executeUpdate();
        }
    }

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
        return query(BASE_SQL + " WHERE cl.item_id=? ORDER BY cl.created_at DESC", itemId);
    }

    /** 我提交的认领申请 */
    public List<Claim> findByClaimant(int claimantId) throws SQLException {
        return query(BASE_SQL + " WHERE cl.claimant_id=? ORDER BY cl.created_at DESC", claimantId);
    }

    /** 我发布的物品收到的认领申请 */
    public List<Claim> findByPublisher(int publisherId) throws SQLException {
        return query(BASE_SQL + " WHERE i.publisher_id=? ORDER BY cl.created_at DESC", publisherId);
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

    private void closeQuietly(Connection c) {
        if (c != null) try { c.close(); } catch (SQLException ignored) { }
    }
}
