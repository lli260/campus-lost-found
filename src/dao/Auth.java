package dao;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * 操作者身份校验（对应 BUG-03 与"登录后重新校验账号状态与角色"）。
 *
 * 所有会修改数据的业务方法都在同一个事务里重新读取操作者的角色与状态，
 * 而不是信任登录时缓存的 User 对象——这样账号被停用 / 降权后，
 * 已经打开的窗口也无法继续越权操作。
 */
public final class Auth {

    private Auth() { }

    /**
     * 在事务内读取操作者角色。
     *
     * @return 角色（STUDENT / ADMIN）；账号不存在或已停用返回 null
     */
    public static String role(Connection c, int actorId) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT role, status FROM user WHERE id=?")) {
            ps.setInt(1, actorId);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return "ACTIVE".equals(rs.getString("status")) ? rs.getString("role") : null;
            }
        }
    }

    public static boolean isAdmin(String role) {
        return "ADMIN".equals(role);
    }

    /** 操作者是否为物品发布者或管理员 */
    public static boolean canManage(String role, int actorId, int publisherId) {
        return role != null && (isAdmin(role) || actorId == publisherId);
    }
}
