package dao;

import model.Item;
import util.DBUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** 失物/拾物信息表 DAO */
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

    public boolean insert(Item it) throws SQLException {
        String sql = "INSERT INTO item(type,title,description,category_id,location,event_time,image_path,status,publisher_id) "
                   + "VALUES (?,?,?,?,?,?,?,?,?)";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, it.getType());
            ps.setString(2, it.getTitle());
            ps.setString(3, it.getDescription());
            ps.setInt(4, it.getCategoryId());
            ps.setString(5, it.getLocation());
            ps.setTimestamp(6, it.getEventTime() == null ? null : Timestamp.valueOf(it.getEventTime()));
            ps.setString(7, it.getImagePath());
            ps.setString(8, "OPEN");
            ps.setInt(9, it.getPublisherId());
            return ps.executeUpdate() == 1;
        }
    }

    public boolean update(Item it) throws SQLException {
        String sql = "UPDATE item SET title=?, description=?, category_id=?, location=?, event_time=?, image_path=? "
                   + "WHERE id=? AND status='OPEN'";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, it.getTitle());
            ps.setString(2, it.getDescription());
            ps.setInt(3, it.getCategoryId());
            ps.setString(4, it.getLocation());
            ps.setTimestamp(5, it.getEventTime() == null ? null : Timestamp.valueOf(it.getEventTime()));
            ps.setString(6, it.getImagePath());
            ps.setInt(7, it.getId());
            return ps.executeUpdate() == 1;
        }
    }

    public boolean updateStatus(int id, String status) throws SQLException {
        String sql = "UPDATE item SET status=? WHERE id=?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, id);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean delete(int id) throws SQLException {
        String sql = "DELETE FROM item WHERE id=?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() == 1;
        }
    }

    /**
     * 下架物品（事务）：物品置 CLOSED（仅 OPEN/CLAIMING 可下架），
     * 同时拒绝其全部待处理认领申请，避免出现挂在已下架物品上的"僵尸申请"。
     *
     * @return 被自动拒绝的申请数量；物品当前状态不允许下架时返回 -1
     */
    public int closeItem(int id) throws SQLException {
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);
            int rejected;
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE claim SET status='REJECTED', handled_at=NOW() WHERE item_id=? AND status='PENDING'")) {
                ps.setInt(1, id);
                rejected = ps.executeUpdate();
            }
            int updated;
            try (PreparedStatement ps = c.prepareStatement(
                    "UPDATE item SET status='CLOSED' WHERE id=? AND status IN ('OPEN','CLAIMING')")) {
                ps.setInt(1, id);
                updated = ps.executeUpdate();
            }
            if (updated == 0) { DBUtil.rollback(c); return -1; }
            c.commit();
            return rejected;
        } catch (SQLException e) {
            DBUtil.rollback(c);
            throw e;
        } finally {
            if (c != null) try { c.close(); } catch (SQLException ignored) { }
        }
    }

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
     * 综合查询（全部条件可空）：类型 / 类别 / 状态 / 关键词 / 地点 / 发布人，按时间倒序取前 limit 条
     */
    public List<Item> search(String type, Integer categoryId, String status,
                             String keyword, String location,
                             Integer publisherId, int limit) throws SQLException {
        StringBuilder sql = new StringBuilder(BASE_SQL + " WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (type != null && !type.isEmpty())              { sql.append(" AND i.type = ?");           params.add(type); }
        if (categoryId != null && categoryId > 0)         { sql.append(" AND i.category_id = ?");    params.add(categoryId); }
        if (status != null && !status.isEmpty())          { sql.append(" AND i.status = ?");         params.add(status); }
        if (keyword != null && !keyword.trim().isEmpty()) { sql.append(" AND (i.title LIKE ? ESCAPE '!' OR i.description LIKE ? ESCAPE '!')");
            String like = "%" + DBUtil.escapeLike(keyword.trim()) + "%"; params.add(like); params.add(like); }
        if (location != null && !location.trim().isEmpty()) { sql.append(" AND i.location LIKE ? ESCAPE '!'");
            params.add("%" + DBUtil.escapeLike(location.trim()) + "%"); }
        if (publisherId != null)                          { sql.append(" AND i.publisher_id = ?");   params.add(publisherId); }
        sql.append(" ORDER BY i.created_at DESC LIMIT ?");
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

    /**
     * 智能匹配：为一条失物(拾物)推荐相反类型、同类别、地点相近、
     * 时间相差 7 天以内的在架记录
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
            sql.append(" AND (i.location LIKE ? "
                     + "OR (i.location IS NOT NULL AND i.location <> '' AND ? LIKE CONCAT('%', i.location, '%')))");
            params.add("%" + loc + "%");
            params.add(loc);
        }
        sql.append(" ORDER BY i.created_at DESC LIMIT ?");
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

    /* ---------------- 统计 ---------------- */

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

    /** 近 months 个月发布趋势: [月份yyyy-MM, 失物数, 拾物数]（缺失月份补 0） */
    public List<Object[]> monthlyStats(int months) throws SQLException {
        String sql = "SELECT DATE_FORMAT(created_at, '%Y-%m') m, "
                   + "SUM(type='LOST') lost, SUM(type='FOUND') found "
                   + "FROM item WHERE created_at >= ? GROUP BY m ORDER BY m";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setTimestamp(1, Timestamp.valueOf(java.time.LocalDate.now()
                    .minusMonths(months - 1L).withDayOfMonth(1).atStartOfDay()));
            try (ResultSet rs = ps.executeQuery()) {
                java.util.Map<String, Object[]> found = new java.util.LinkedHashMap<>();
                while (rs.next()) {
                    found.put(rs.getString(1), new Object[]{rs.getString(1), rs.getInt(2), rs.getInt(3)});
                }
                List<Object[]> list = new ArrayList<>();
                java.time.YearMonth ym = java.time.YearMonth.now().minusMonths(months - 1L);
                for (int i = 0; i < months; i++) {
                    String key = ym.toString();
                    list.add(found.getOrDefault(key, new Object[]{key, 0, 0}));
                    ym = ym.plusMonths(1);
                }
                return list;
            }
        }
    }
}
