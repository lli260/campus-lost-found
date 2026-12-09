package dao;

import model.User;
import util.DBUtil;
import util.SecurityUtil;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.util.ArrayList;
import java.util.List;

/**
 * 用户表 DAO。
 *
 * 改进（对应 BUG-10）：
 * - 密码改为 PBKDF2 加盐哈希（见 {@link SecurityUtil}）；
 * - 登录成功后自动把历史无盐 SHA-256 摘要升级为新格式；
 * - 管理员重置密码不再固定为 123456，而是生成随机一次性密码，
 *   并标记"下次登录必须修改"（{@code must_change_pwd}）。
 */
public class UserDAO {

    private static Boolean hasMustChangeColumn;

    /** 是否已执行包含 must_change_pwd 的建表 / 迁移脚本（未执行时降级为不强制改密） */
    private static synchronized boolean hasMustChangeColumn() {
        if (hasMustChangeColumn == null) {
            boolean found = false;
            try (Connection c = DBUtil.getConnection();
                 PreparedStatement ps = c.prepareStatement(
                         "SELECT COUNT(*) FROM information_schema.COLUMNS "
                       + "WHERE TABLE_SCHEMA=DATABASE() AND TABLE_NAME='user' "
                       + "AND COLUMN_NAME='must_change_pwd'");
                 ResultSet rs = ps.executeQuery()) {
                rs.next();
                found = rs.getInt(1) > 0;
            } catch (SQLException ignored) {
                found = false;
            }
            hasMustChangeColumn = found;
        }
        return hasMustChangeColumn;
    }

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

    /**
     * 登录校验。
     *
     * @return 用户名与密码都正确时返回 User，否则返回 null；
     *         若命中历史无盐摘要，会顺带把密码升级为 PBKDF2 加盐格式
     */
    public User authenticate(String username, String password) throws SQLException {
        User u = findByUsername(username);
        if (u == null || !SecurityUtil.matches(password, u.getPassword())) return null;
        if (SecurityUtil.isLegacy(u.getPassword())) {
            String upgraded = SecurityUtil.hash(password);
            try (Connection c = DBUtil.getConnection();
                 PreparedStatement ps = c.prepareStatement(
                         "UPDATE user SET password=? WHERE id=?")) {
                ps.setString(1, upgraded);
                ps.setInt(2, u.getId());
                if (ps.executeUpdate() == 1) u.setPassword(upgraded);
            }
        }
        return u;
    }

    /** 注册新用户（密码自动加盐哈希） */
    public boolean insert(User u) throws SQLException {
        String sql = "INSERT INTO user(username, password, real_name, phone, email) VALUES (?,?,?,?,?)";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, u.getUsername());
            ps.setString(2, SecurityUtil.hash(u.getPassword()));
            ps.setString(3, u.getRealName());
            ps.setString(4, u.getPhone());
            ps.setString(5, u.getEmail());
            return ps.executeUpdate() == 1;
        }
    }

    public List<User> list(String keyword) throws SQLException {
        StringBuilder sql = new StringBuilder("SELECT * FROM user WHERE 1=1");
        List<Object> params = new ArrayList<>();
        if (keyword != null && !keyword.trim().isEmpty()) {
            sql.append(" AND (username LIKE ? ESCAPE '!' OR real_name LIKE ? ESCAPE '!' "
                     + "OR phone LIKE ? ESCAPE '!')");
            String like = "%" + DBUtil.escapeLike(keyword.trim()) + "%";
            params.add(like);
            params.add(like);
            params.add(like);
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

    public boolean updateProfile(int id, String realName, String phone, String email)
            throws SQLException {
        String sql = "UPDATE user SET real_name=?, phone=?, email=? WHERE id=?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, realName);
            ps.setString(2, phone);
            ps.setString(3, email);
            ps.setInt(4, id);
            return ps.executeUpdate() == 1;
        }
    }

    /* ---------------- 管理员操作（事务内校验操作者必须是启用状态的管理员） ---------------- */

    public Result updateStatus(int id, String status, int actorId) throws SQLException {
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);
            if (!Auth.isAdmin(Auth.role(c, actorId))) {
                c.rollback();
                return Result.of(Result.Code.FORBIDDEN);
            }
            if (id == actorId) {
                c.rollback();
                return Result.of(Result.Code.INVALID);          // 不能停用自己
            }
            int n;
            try (PreparedStatement ps = c.prepareStatement("UPDATE user SET status=? WHERE id=?")) {
                ps.setString(1, status);
                ps.setInt(2, id);
                n = ps.executeUpdate();
            }
            if (n != 1) {
                c.rollback();
                return Result.of(Result.Code.NOT_FOUND);
            }
            LogDAO.insert(c, actorId, ("DISABLED".equals(status) ? "停用" : "启用")
                    + "用户 " + usernameOf(c, id));
            c.commit();
            return Result.ok();
        } catch (SQLException e) {
            DBUtil.rollback(c);
            throw e;
        } finally {
            DBUtil.closeQuietly(c);
        }
    }

    public Result updateRole(int id, String role, int actorId) throws SQLException {
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);
            if (!Auth.isAdmin(Auth.role(c, actorId))) {
                c.rollback();
                return Result.of(Result.Code.FORBIDDEN);
            }
            if (id == actorId) {
                c.rollback();
                return Result.of(Result.Code.INVALID);          // 不能修改自己的角色
            }
            int n;
            try (PreparedStatement ps = c.prepareStatement("UPDATE user SET role=? WHERE id=?")) {
                ps.setString(1, role);
                ps.setInt(2, id);
                n = ps.executeUpdate();
            }
            if (n != 1) {
                c.rollback();
                return Result.of(Result.Code.NOT_FOUND);
            }
            LogDAO.insert(c, actorId, "将用户 " + usernameOf(c, id)
                    + ("ADMIN".equals(role) ? " 设为管理员" : " 设为学生"));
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
     * 管理员重置密码：生成随机一次性密码，并要求用户下次登录时修改。
     *
     * @return 生成的一次性密码（请展示给管理员，由其转告用户）；失败返回 null
     */
    public String resetPassword(int id, int actorId) throws SQLException {
        String temp = SecurityUtil.randomPassword(10);
        Connection c = null;
        try {
            c = DBUtil.getConnection();
            c.setAutoCommit(false);
            if (!Auth.isAdmin(Auth.role(c, actorId))) {
                c.rollback();
                return null;
            }
            String sql = hasMustChangeColumn()
                    ? "UPDATE user SET password=?, must_change_pwd=1 WHERE id=?"
                    : "UPDATE user SET password=? WHERE id=?";
            int n;
            try (PreparedStatement ps = c.prepareStatement(sql)) {
                ps.setString(1, SecurityUtil.hash(temp));
                ps.setInt(2, id);
                n = ps.executeUpdate();
            }
            if (n != 1) {
                c.rollback();
                return null;
            }
            LogDAO.insert(c, actorId, "重置用户 " + usernameOf(c, id) + " 的密码");
            c.commit();
            return temp;
        } catch (SQLException e) {
            DBUtil.rollback(c);
            throw e;
        } finally {
            DBUtil.closeQuietly(c);
        }
    }

    /** 用户修改自己的密码；成功后清除"必须修改密码"标记 */
    public boolean changePassword(int id, String newPassword) throws SQLException {
        String sql = hasMustChangeColumn()
                ? "UPDATE user SET password=?, must_change_pwd=0 WHERE id=?"
                : "UPDATE user SET password=? WHERE id=?";
        try (Connection c = DBUtil.getConnection(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, SecurityUtil.hash(newPassword));
            ps.setInt(2, id);
            return ps.executeUpdate() == 1;
        }
    }

    /** 该用户是否被要求下次登录时修改密码（未执行迁移脚本时恒为 false） */
    public boolean mustChangePassword(int id) throws SQLException {
        if (!hasMustChangeColumn()) return false;
        try (Connection c = DBUtil.getConnection();
             PreparedStatement ps = c.prepareStatement(
                     "SELECT must_change_pwd FROM user WHERE id=?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() && rs.getInt(1) == 1;
            }
        }
    }

    private String usernameOf(Connection c, int id) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT username FROM user WHERE id=?")) {
            ps.setInt(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString(1) : ("#" + id);
            }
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
