package dao;

import model.OperLog;
import util.DBUtil;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 操作日志表 DAO（对应 BUG-12）。
 *
 * 改进前：所有异常被完全吞掉，业务成功但审计记录可能静默丢失。
 * 改进后：
 * - {@link #insert(Connection, Integer, String)} 与业务共用同一事务，业务回滚则日志回滚，
 *   关键操作（发布 / 认领 / 审核 / 下架 / 删除）因此真正做到"全留痕"；
 * - {@link #insert(Integer, String)} 仍是非关键场景的尽力而为写入，但失败时会
 *   输出到标准错误、写入本地补偿文件 logs/audit-fallback.log，并累计失败次数，
 *   管理员可在"操作日志"页看到告警，而不是无从得知日志缺失。
 */
public class LogDAO {

    private static final int MAX_ACTION = 200;
    private static final AtomicInteger FAILURES = new AtomicInteger();
    private static final Deque<String> RECENT_FAILURES = new ArrayDeque<>();
    private static final DateTimeFormatter TS =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    /**
     * 记录一条操作日志（独立连接，尽力而为）。
     * 失败不会影响业务，但会留下本地补偿记录并计入失败统计。
     */
    public static void insert(Integer userId, String action) {
        try (Connection c = DBUtil.getConnection()) {
            insert(c, userId, action);
        } catch (Exception e) {
            onFailure(userId, action, e);
        }
    }

    /**
     * 在给定事务中记录一条操作日志。
     * 日志写入失败会抛出 SQLException 并导致业务事务一起回滚——这是刻意的取舍：
     * 关键操作要么连同审计记录一起成功，要么一起失败。
     */
    public static void insert(Connection c, Integer userId, String action) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO log(user_id, action) VALUES (?,?)")) {
            if (userId == null) ps.setNull(1, Types.INTEGER);
            else ps.setInt(1, userId);
            ps.setString(2, truncate(action));
            ps.executeUpdate();
        }
    }

    /** 日志写入失败次数（本次运行累计） */
    public static int failureCount() {
        return FAILURES.get();
    }

    /** 最近的日志写入失败原因（最多保留 20 条） */
    public static List<String> recentFailures() {
        synchronized (RECENT_FAILURES) {
            return new ArrayList<>(RECENT_FAILURES);
        }
    }

    private static void onFailure(Integer userId, String action, Exception e) {
        FAILURES.incrementAndGet();
        String line = LocalDateTime.now().format(TS) + " | user=" + userId
                + " | action=" + truncate(action) + " | error=" + e.getMessage();
        System.err.println("[日志写入失败] " + line);
        synchronized (RECENT_FAILURES) {
            RECENT_FAILURES.addLast(line);
            while (RECENT_FAILURES.size() > 20) RECENT_FAILURES.removeFirst();
        }
        appendFallback(line);
    }

    /** 本地补偿：即使数据库日志表不可用，也留下一条可追溯的记录 */
    private static void appendFallback(String line) {
        try {
            File dir = new File(System.getProperty("campus.home", "."), "logs");
            if (!dir.exists() && !dir.mkdirs()) return;
            File f = new File(dir, "audit-fallback.log");
            try (PrintWriter w = new PrintWriter(new FileWriter(f, true))) {
                w.println(line);
            }
        } catch (IOException ignored) {
            // 连本地补偿都写不了时只能放弃，已在标准错误中输出过
        }
    }

    private static String truncate(String action) {
        if (action == null) return "";
        return action.length() > MAX_ACTION ? action.substring(0, MAX_ACTION) : action;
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

    public int countAll() throws SQLException {
        try (Connection c = DBUtil.getConnection();
             Statement st = c.createStatement();
             ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM log")) {
            rs.next();
            return rs.getInt(1);
        }
    }
}
