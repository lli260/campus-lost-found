package dao;

import model.Item;
import util.DBUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 失物/拾物信息表 DAO。
 *
 * 改进（对应 BUG-03 / BUG-04 / BUG-05 / BUG-11）：
 * - 所有写操作都接收 actorId，并在同一事务内通过 {@link Auth} 校验操作者角色与物品归属，
 *   权限不再只停留在 UI 层；
 * - {@link #search} 支持"默认不含已下架"，且该条件在 SQL 中下推到 LIMIT 之前，
 *   避免"先取 500 条再在 Java 里剔除已下架"导致的有效数据被静默截断；
 * - 新增 {@link #countSearch} 用于给出真实总数与截断提示；
 * - 智能匹配的地点 LIKE 统一转义通配符（含把数据库列当模式的反向匹配）。
 */
public class ItemDAO {

    private static final String BASE_SQL =
            "SELECT i.*, c.name AS cat_name, COALESCE(NULLIF(u.real_name,''), u.username) AS pub_name "
          + "FROM item i JOIN category c ON i.category_id = c.id "
          + "JOIN user u ON i.publisher_id = u.id ";

    private Item mapRow(ResultSet rs) throws SQLException {
        Item it = new Item();
        it.setId(rs.getInt("id"));
        it.setType(rs.getString("type"));
        it.setTitle(rs.getString("title"));
        it.setDescription(rs.getString("description"));
        it.setCategoryId(rs.getInt("category_id"));
        it.setCategoryName(rs.getString("cat_name"));
        it.setLocation(rs.getString("location"));
        Timestamp ev = rs.getTimestamp("event_time");
        it.setEventTime(ev == null ? null : ev.toLocalDateTime());
        it.setImagePath(rs.getString("image_path"));
        it.setStatus(rs.getString("status"));
        it.setPublisherId(rs.getInt("publisher_id"));
        it.setPublisherName(rs.getString("pub_name"));
        Timestamp ct = rs.getTimestamp("created_at");
        it.setCreatedAt(ct == null ? null : ct.toLocalDateTime());
        return it;
    }

    /* ======================= 写操作（均带权限校验） ======================= */

    /** 发布信息：发布者必须是操作者本人，且账号处于启用状态 */
    public Result insert(Item it, int actorId) throws SQLException {
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);

            String role = Auth.role(c, actorId);
            if (role == null || it.getPublisherId() != actorId) {
                c.rollback();
                return Result.of(Result.Code.FORBIDDEN);
            }

            String sql = "INSERT INTO item(type,title,description,category_id,location,event_time,"
                       + "image_path,status,publisher_id) VALUES (?,?,?,?,?,?,?,?,?)";
            int n;
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, it.getType());
                ps.setString(2, it.getTitle());
                ps.setString(3, it.getDescription());
                ps.setInt(4, it.getCategoryId());
                ps.setString(5, it.getLocation());
                ps.setTimestamp(6, it.getEventTime() == null ? null
                        : Timestamp.valueOf(it.getEventTime()));
                ps.setString(7, it.getImagePath());
                ps.setString(8, "OPEN");
                ps.setInt(9, actorId);
                n = ps.executeUpdate();
            }
            if (n != 1) {
                c.rollback();
                return Result.of(Result.Code.INVALID);
            }

            LogDAO.insert(c, actorId,
                    "发布" + ("LOST".equals(it.getType()) ? "失物" : "拾物")
                  + "信息【" + it.getTitle() + "】");

            c.commit();
            return Result.ok();
        } catch (SQLException e) {
            DBUtil.rollback(c);
            throw e;
        } finally {
            DBUtil.closeQuietly(c);
        }
    }

    /** 编辑信息：仅发布者本人或管理员，且物品必须仍处于 OPEN 状态 */
    public Result update(Item it, int actorId) throws SQLException {
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);

            int publisherId;
            String status;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT publisher_id, status FROM item WHERE id=? FOR UPDATE")) {
                ps.setInt(1, it.getId());
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) { c.rollback(); return Result.of(Result.Code.NOT_FOUND); }
                    publisherId = rs.getInt(1);
                    status = rs.getString(2);
                }
            }

            String role = Auth.role(c, actorId);
            if (!Auth.canManage(role, actorId, publisherId)) {
                c.rollback();
                return Result.of(Result.Code.FORBIDDEN);
            }
            if (!"OPEN".equals(status)) {
                c.rollback();
                return Result.of(Result.Code.STATE_CHANGED);     // 已被认领 / 已下架，不可编辑
            }

            int n;
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE item SET title=?, description=?, category_id=?, location=?, "
                  + "event_time=?, image_path=? WHERE id=? AND status='OPEN'")) {
                ps.setString(1, it.getTitle());
                ps.setString(2, it.getDescription());
                ps.setInt(3, it.getCategoryId());
                ps.setString(4, it.getLocation());
                ps.setTimestamp(5, it.getEventTime() == null ? null
                        : Timestamp.valueOf(it.getEventTime()));
                ps.setString(6, it.getImagePath());
                ps.setInt(7, it.getId());
                n = ps.executeUpdate();
            }
            if (n != 1) {
                c.rollback();
                return Result.of(Result.Code.STATE_CHANGED);
            }

            LogDAO.insert(c, actorId, "更新信息【" + it.getTitle() + "】");

            c.commit();
            return Result.ok();
        } catch (SQLException e) {
            DBUtil.rollback(c);
            throw e;
        } finally {
            DBUtil.closeQuietly(c);
        }
    }

    /**
     * 下架物品（事务）：物品置 CLOSED（仅 OPEN / CLAIMING 可下架），
     * 同时拒绝其全部待处理认领申请，避免出现挂在已下架物品上的"僵尸申请"。
     *
     * @return 成功时 value 为被自动拒绝的申请数量
     */
    public Result closeItem(int id, int actorId) throws SQLException {
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);

            int publisherId;
            String status, title;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT publisher_id, status, title FROM item WHERE id=? FOR UPDATE")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) { c.rollback(); return Result.of(Result.Code.NOT_FOUND); }
                    publisherId = rs.getInt(1);
                    status = rs.getString(2);
                    title = rs.getString(3);
                }
            }

            String role = Auth.role(c, actorId);
            if (!Auth.canManage(role, actorId, publisherId)) {
                c.rollback();
                return Result.of(Result.Code.FORBIDDEN);
            }
            if (!"OPEN".equals(status) && !"CLAIMING".equals(status)) {
                c.rollback();
                return Result.of(Result.Code.STATE_CHANGED);
            }

            int rejected;
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE claim SET status='REJECTED', handled_at=NOW() "
                  + "WHERE item_id=? AND status='PENDING'")) {
                ps.setInt(1, id);
                rejected = ps.executeUpdate();
            }

            int updated;
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE item SET status='CLOSED' WHERE id=? AND status IN ('OPEN','CLAIMING')")) {
                ps.setInt(1, id);
                updated = ps.executeUpdate();
            }
            if (updated != 1) {
                c.rollback();
                return Result.of(Result.Code.STATE_CHANGED);
            }

            LogDAO.insert(c, actorId, "下架信息【" + title + "】"
                    + (rejected > 0 ? "，同时拒绝 " + rejected + " 条待处理申请" : ""));

            c.commit();
            return Result.ok(rejected);
        } catch (SQLException e) {
            DBUtil.rollback(c);
            throw e;
        } finally {
            DBUtil.closeQuietly(c);
        }
    }

    /** 删除物品：仅发布者本人或管理员；相关认领记录随外键级联删除 */
    public Result delete(int id, int actorId) throws SQLException {
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);

            int publisherId;
            String title;
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT publisher_id, title FROM item WHERE id=? FOR UPDATE")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) { c.rollback(); return Result.of(Result.Code.NOT_FOUND); }
                    publisherId = rs.getInt(1);
                    title = rs.getString(2);
                }
            }

            String role = Auth.role(c, actorId);
            if (!Auth.canManage(role, actorId, publisherId)) {
                c.rollback();
                return Result.of(Result.Code.FORBIDDEN);
            }

            int n;
            try (PreparedStatement ps = c.prepareStatement("DELETE FROM item WHERE id=?")) {
                ps.setInt(1, id);
                n = ps.executeUpdate();
            }
            if (n != 1) {
                c.rollback();
                return Result.of(Result.Code.STATE_CHANGED);
            }

            LogDAO.insert(c, actorId, "删除信息【" + title + "】");

            c.commit();
            return Result.ok();
        } catch (SQLException e) {
            DBUtil.rollback(c);
            throw e;
        } finally {
            DBUtil.closeQuietly(c);
        }
    }

    /** 直接指定状态（仅管理员，用于运维 / 数据修复场景） */
    public Result updateStatus(int id, String status, int actorId) throws SQLException {
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);

            if (!Auth.isAdmin(Auth.role(c, actorId))) {
                c.rollback();
                return Result.of(Result.Code.FORBIDDEN);
            }

            String title;
            try (PreparedStatement ps = c.prepareStatement("SELECT title FROM item WHERE id=? FOR UPDATE")) {
                ps.setInt(1, id);
                try (ResultSet rs = ps.executeQuery()) {
                    if (!rs.next()) { c.rollback(); return Result.of(Result.Code.NOT_FOUND); }
                    title = rs.getString(1);
                }
            }

            int n;
            try (PreparedStatement ps = c.prepareStatement("UPDATE item SET status=? WHERE id=?")) {
                ps.setString(1, status);
                ps.setInt(2, id);
                n = ps.executeUpdate();
            }
            if (n != 1) {
                c.rollback();
                return Result.of(Result.Code.STATE_CHANGED);
            }

            LogDAO.insert(c, actorId, "将信息【" + title + "】状态改为 " + status);

            c.commit();
            return Result.ok();
        } catch (SQLException e) {
            DBUtil.rollback(c);
            throw e;
        } finally {
            DBUtil.closeQuietly(c);
        }
    }

    /* ======================= 查询 ======================= */

    public Item findById(int id) throws SQLException {
        String sql = BASE_SQL + " WHERE i.id = ?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    /**
     * 综合查询（全部条件可空）：类型 / 类别 / 状态 / 关键词 / 地点 / 发布人，
     * 按时间倒序取前 limit 条。
     *
     * @param excludeClosed 为 true 时在 SQL 中排除已下架信息（该过滤发生在 LIMIT 之前，
     *                      因此不会因为已下架记录占满 limit 而漏掉更早的有效记录）
     */
    public List<Item> search(String type, Integer categoryId, String status,
                             String keyword, String location,
                             Integer publisherId, int limit, boolean excludeClosed) throws SQLException {
        StringBuilder sql = new StringBuilder(BASE_SQL);
        List<Object> params = new ArrayList<>();
        appendWhere(sql, params, type, categoryId, status, keyword, location, publisherId,
                excludeClosed);
        sql.append(" ORDER BY i.created_at DESC, i.id DESC LIMIT ?");
        params.add(limit);
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                List<Item> list = new ArrayList<>();
                while (rs.next()) list.add(mapRow(rs));
                return list;
            }
        }
    }

    /** 与 {@link #search} 相同条件下的总条数，用于"已达上限"提示 */
    public int countSearch(String type, Integer categoryId, String status,
                           String keyword, String location,
                           Integer publisherId, boolean excludeClosed) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT COUNT(*) FROM item i JOIN category c ON i.category_id = c.id "
              + "JOIN user u ON i.publisher_id = u.id ");
        List<Object> params = new ArrayList<>();
        appendWhere(sql, params, type, categoryId, status, keyword, location, publisherId,
                excludeClosed);
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    private void appendWhere(StringBuilder sql, List<Object> params,
                             String type, Integer categoryId, String status,
                             String keyword, String location, Integer publisherId,
                             boolean excludeClosed) {
        sql.append(" WHERE 1=1");
        if (type != null && !type.isEmpty()) {
            sql.append(" AND i.type = ?");
            params.add(type);
        }
        if (categoryId != null && categoryId > 0) {
            sql.append(" AND i.category_id = ?");
            params.add(categoryId);
        }
        if (status != null && !status.isEmpty()) {
            sql.append(" AND i.status = ?");
            params.add(status);
        } else if (excludeClosed) {
            sql.append(" AND i.status <> 'CLOSED'");
        }
        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append(" AND (i.title LIKE ? ESCAPE '!' OR i.description LIKE ? ESCAPE '!')");
            String like = "%" + DBUtil.escapeLike(keyword.trim()) + "%";
            params.add(like);
            params.add(like);
        }
        if (location != null && !location.trim().isEmpty()) {
            sql.append(" AND i.location LIKE ? ESCAPE '!'");
            params.add("%" + DBUtil.escapeLike(location.trim()) + "%");
        }
        if (publisherId != null) {
            sql.append(" AND i.publisher_id = ?");
            params.add(publisherId);
        }
    }

    /**
     * 智能匹配：为一条失物(拾物)推荐相反类型、同类别、地点相近、
     * 时间相差 7 天以内的在架记录。
     *
     * 地点双向匹配都已转义 LIKE 通配符：
     * - 正向：目标地点作为模式，% / _ / ! 按普通字符处理；
     * - 反向：数据库列作为模式，先在 SQL 中把列文本转义，避免列值里的 % / _ 扩大匹配范围。
     */
    public List<Item> findMatches(Item target, int limit) throws SQLException {
        StringBuilder sql = new StringBuilder(BASE_SQL
                + " WHERE i.type <> ? AND i.status = 'OPEN' AND i.category_id = ? AND i.id <> ?");
        List<Object> params = new ArrayList<>();
        params.add(target.getType());
        params.add(target.getCategoryId());
        params.add(target.getId());
        if (target.getEventTime() != null) {
            sql.append(" AND i.event_time BETWEEN ? AND ?");
            params.add(Timestamp.valueOf(target.getEventTime().minusDays(7)));
            params.add(Timestamp.valueOf(target.getEventTime().plusDays(7)));
        }
        String loc = target.getLocation() == null ? "" : target.getLocation().trim();
        if (!loc.isEmpty()) {
            // 第二个分支要求对方记录的 location 非空，否则 CONCAT 结果为 '%%' 会匹配任何目标地点
            sql.append(" AND (i.location LIKE ? ESCAPE '!' "
                     + "OR (i.location IS NOT NULL AND i.location <> '' "
                     + "AND ? LIKE CONCAT(CONCAT('%', " + DBUtil.escapeLikeColumn("i.location")
                     + "), '%') ESCAPE '!'))");
            params.add("%" + DBUtil.escapeLike(loc) + "%");
            params.add(loc);
        }
        sql.append(" ORDER BY i.created_at DESC, i.id DESC LIMIT ?");
        params.add(limit);
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                List<Item> list = new ArrayList<>();
                while (rs.next()) list.add(mapRow(rs));
                return list;
            }
        }
    }

    /** 某个图片是否仍被任何物品引用（用于安全清理孤儿文件） */
    public boolean isImageReferenced(String imagePath) throws SQLException {
        if (imagePath == null || imagePath.trim().isEmpty()) return false;
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT COUNT(*) FROM item WHERE image_path=?")) {
            ps.setString(1, imagePath);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    /* ======================= 统计 ======================= */

    public int countAll() throws SQLException {
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM item")) {
            rs.next();
            return rs.getInt(1);
        }
    }

    public int countByStatus(String status) throws SQLException {
        String sql = "SELECT COUNT(*) FROM item WHERE status = ?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, status);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    /** 各类别物品数量: [类别名, 数量] */
    public List<Object[]> categoryStats() throws SQLException {
        String sql = "SELECT c.name, COUNT(i.id) FROM category c "
                   + "LEFT JOIN item i ON i.category_id = c.id GROUP BY c.id, c.name ORDER BY c.id";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Object[]> list = new ArrayList<>();
            while (rs.next()) list.add(new Object[]{rs.getString(1), rs.getInt(2)});
            return list;
        }
    }

    /**
     * 近 months 个月发布趋势: [月份yyyy-MM, 失物数, 拾物数]（缺失月份补 0）。
     * 按月聚合放在 Java 侧完成，避免依赖具体数据库的日期格式化函数。
     */
    public List<Object[]> monthlyStats(int months) throws SQLException {
        String sql = "SELECT created_at, type FROM item WHERE created_at >= ?";
        Map<String, int[]> agg = new LinkedHashMap<>();
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(LocalDate.now()
                    .minusMonths(months - 1L).withDayOfMonth(1).atStartOfDay()));
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Timestamp ts = rs.getTimestamp(1);
                    if (ts == null) continue;
                    String key = YearMonth.from(ts.toLocalDateTime()).toString();
                    int[] cnt = agg.computeIfAbsent(key, k -> new int[2]);
                    if ("LOST".equals(rs.getString(2))) cnt[0]++;
                    else if ("FOUND".equals(rs.getString(2))) cnt[1]++;
                }
            }
        }
        List<Object[]> list = new ArrayList<>();
        YearMonth ym = YearMonth.now().minusMonths(months - 1L);
        for (int i = 0; i < months; i++) {
            String key = ym.toString();
            int[] cnt = agg.getOrDefault(key, new int[2]);
            list.add(new Object[]{key, cnt[0], cnt[1]});
            ym = ym.plusMonths(1);
        }
        return list;
    }
}
