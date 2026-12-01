package dao;

import model.OperLog;
import util.DBUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** 操作日志表 DAO：写日志绝不影响主业务 */
public class LogDAO {

    /**
     * 记录一条操作日志。
     * 内部捕获所有异常直接吞掉——日志只是锦上添花，绝不能让业务操作因此失败。
     */
    public static void insert(Integer userId, String action) {
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO log(user_id, action) VALUES (?,?)")) {
            if (userId == null) ps.setNull(1, Types.INTEGER);
            else ps.setInt(1, userId);
            ps.setString(2, action.length() > 200 ? action.substring(0, 200) : action);
            ps.executeUpdate();
        } catch (Exception ignored) { }
    }

    /** 最近 limit 条日志（LEFT JOIN 用户，操作人缺失时显示"系统"） */
    public List<OperLog> listRecent(int limit) throws SQLException {
        String sql = "SELECT l.*, COALESCE(NULLIF(u.real_name,''), u.username) AS uname "
                   + "FROM log l LEFT JOIN user u ON l.user_id = u.id "
                   + "ORDER BY l.created_at DESC, l.id DESC LIMIT ?";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, limit);
            try (ResultSet rs = ps.executeQuery()) {
                List<OperLog> list = new ArrayList<>();
                while (rs.next()) {
                    OperLog log = new OperLog();
                    log.setId(rs.getInt("id"));
                    int uid = rs.getInt("user_id");
                    log.setUserId(rs.wasNull() ? null : uid);
                    String name = rs.getString("uname");
                    log.setUserName(name == null || name.trim().isEmpty() ? "系统" : name);
                    log.setAction(rs.getString("action"));
                    Timestamp t = rs.getTimestamp("created_at");
                    log.setCreatedAt(t == null ? null : t.toLocalDateTime());
                    list.add(log);
                }
                return list;
            }
        }
    }
}
