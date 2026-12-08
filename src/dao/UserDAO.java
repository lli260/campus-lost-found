package dao;

import model.User;
import util.DBUtil;
import util.SecurityUtil;

import java.sql.*;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 用户表 DAO */
public class UserDAO {

    private User mapRow(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getInt("id"));
        u.setUsername(rs.getString("username"));
        u.setPassword(rs.getString("password"));
        u.setRealName(rs.getString("real_name"));
        u.setPhone(rs.getString("phone"));
        u.setEmail(rs.getString("email"));
        u.setRole(rs.getString("role"));
        u.setStatus(rs.getString("status"));
        Timestamp t = rs.getTimestamp("created_at");
        u.setCreatedAt(t == null ? null : t.toLocalDateTime());
        return u;
    }

    public User findByUsername(String username) throws SQLException {
        String sql = "SELECT * FROM user WHERE username = ?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public User findById(int id) throws SQLException {
        String sql = "SELECT * FROM user WHERE id = ?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? mapRow(rs) : null;
            }
        }
    }

    public boolean exists(String username) throws SQLException {
        return findByUsername(username) != null;
    }

    /** 注册新用户（密码自动 SHA-256 加密） */
    public boolean insert(User u) throws SQLException {
        String sql = "INSERT INTO user(username, password, real_name, phone, email) VALUES (?,?,?,?,?)";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, u.getUsername());
            ps.setString(2, SecurityUtil.sha256(u.getPassword()));
            ps.setString(3, u.getRealName());
            ps.setString(4, u.getPhone());
            ps.setString(5, u.getEmail());
            return ps.executeUpdate() == 1;
        }
    }

    public List<User> list(String keyword) throws SQLException {
        StringBuilder sql = new StringBuilder(
                "SELECT * FROM user WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append(" AND (username LIKE ? ESCAPE '!' OR real_name LIKE ? ESCAPE '!' OR phone LIKE ? ESCAPE '!')");
            String like = "%" + DBUtil.escapeLike(keyword.trim()) + "%";
            params.add(like); params.add(like); params.add(like);
        }
        sql.append(" ORDER BY id");
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) ps.setObject(i + 1, params.get(i));
            try (ResultSet rs = ps.executeQuery()) {
                List<User> list = new ArrayList<>();
                while (rs.next()) list.add(mapRow(rs));
                return list;
            }
        }
    }

    public boolean updateProfile(int id, String realName, String phone, String email) throws SQLException {
        String sql = "UPDATE user SET real_name=?, phone=?, email=? WHERE id=?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, realName);
            ps.setString(2, phone);
            ps.setString(3, email);
            ps.setInt(4, id);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean updateStatus(int id, String status) throws SQLException {
        String sql = "UPDATE user SET status=? WHERE id=?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, status);
            ps.setInt(2, id);
            return ps.executeUpdate() == 1;
        }
    }

    public boolean updateRole(int id, String role) throws SQLException {
        String sql = "UPDATE user SET role=? WHERE id=?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, role);
            ps.setInt(2, id);
            return ps.executeUpdate() == 1;
        }
    }

    /** 管理员重置密码为 123456 */
    public boolean resetPassword(int id) throws SQLException {
        String sql = "UPDATE user SET password=? WHERE id=?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, SecurityUtil.sha256("123456"));
            ps.setInt(2, id);
            return ps.executeUpdate() == 1;
        }
    }

    public int count() throws SQLException {
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM user")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
