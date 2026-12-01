package dao;

import model.Notice;
import util.DBUtil;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/** 系统公告表 DAO */
public class NoticeDAO {

    /** 全部公告（含发布人姓名），最新在前 */
    public List<Notice> list() throws SQLException {
        String sql = "SELECT n.*, COALESCE(NULLIF(u.real_name,''), u.username) AS admin_name "
                   + "FROM notice n LEFT JOIN user u ON n.admin_id = u.id "
                   + "ORDER BY n.created_at DESC, n.id DESC";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Notice> list = new ArrayList<>();
            while (rs.next()) {
                Notice n = new Notice();
                n.setId(rs.getInt("id"));
                n.setTitle(rs.getString("title"));
                n.setContent(rs.getString("content"));
                n.setAdminName(rs.getString("admin_name"));
                Timestamp t = rs.getTimestamp("created_at");
                n.setCreatedAt(t == null ? null : t.toLocalDateTime());
                list.add(n);
            }
            return list;
        }
    }

    public boolean insert(String title, String content, Integer adminId) throws SQLException {
        String sql = "INSERT INTO notice(title, content, admin_id) VALUES (?,?,?)";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, title);
            ps.setString(2, content);
            if (adminId == null) ps.setNull(3, Types.INTEGER);
            else ps.setInt(3, adminId);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean delete(int id) throws SQLException {
        String sql = "DELETE FROM notice WHERE id=?";
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            return ps.executeUpdate() == 1;
        }
    }
}
