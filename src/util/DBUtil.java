package util;

import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/**
 * 数据库工具类：使用嵌入式 H2 数据库，零安装、零配置。
 *
 * 数据文件放在用户目录下（默认 %LOCALAPPDATA%\CampusLostFound\data），
 * 首次运行自动建表并写入演示数据，之后每次启动直接打开同一个文件。
 *
 * 目录可通过系统属性覆盖：
 *   -Dcampus.home=...   应用数据根目录（数据库、图片、日志都在其下）
 */
public final class DBUtil {

    /** H2 数据库文件名（实际文件为 campus_lost_found.mv.db） */
    private static final String DB_NAME = "campus_lost_found";

    private static final String USER = "sa";
    private static final String PASS = "";

    /** 连接串；为 null 表示初始化失败 */
    private static final String URL;
    /** 初始化失败原因；为 null 表示一切正常 */
    private static final String INIT_ERROR;

    private static final Object INIT_LOCK = new Object();
    private static volatile boolean initialized = false;

    static {
        String url = null;
        String error = null;
        try {
            File data = new File(home(), "data");
            if (!data.exists() && !data.mkdirs() && !data.isDirectory()) {
                throw new IOException("无法创建数据目录: " + data.getAbsolutePath());
            }
            String dbPath = new File(data, DB_NAME).getAbsolutePath().replace('\\', '/');
            // DATABASE_TO_LOWER：让未加引号的标识符保持小写，与 DAO 中的列名一致
            // NON_KEYWORDS=USER：user 在 H2 中是关键字，这里放行
            url = "jdbc:h2:file:" + dbPath
                    + ";DATABASE_TO_LOWER=TRUE"
                    + ";NON_KEYWORDS=USER"
                    + ";AUTO_SERVER=TRUE";
            Class.forName("org.h2.Driver");
        } catch (Throwable e) {
            error = "初始化本地数据库失败: " + e.getMessage();
        }
        URL = url;
        INIT_ERROR = error;
    }

    private DBUtil() { }

    /** 应用数据根目录：数据库、图片、日志统一放在这里 */
    public static File home() {
        String prop = System.getProperty("campus.home");
        if (prop != null && !prop.trim().isEmpty()) {
            return new File(prop.trim());
        }
        String local = System.getenv("LOCALAPPDATA");
        if (local != null && !local.trim().isEmpty()) {
            return new File(local, "CampusLostFound");
        }
        return new File(System.getProperty("user.home", "."), ".campus-lost-found");
    }

    /** 数据目录（数据库文件所在目录） */
    public static File dataDir() {
        return new File(home(), "data");
    }

    public static Connection getConnection() throws SQLException {
        if (INIT_ERROR != null) {
            throw new SQLException(INIT_ERROR
                    + "\n请检查当前用户是否有权限写入目录：" + home().getAbsolutePath());
        }
        ensureSchema();
        return DriverManager.getConnection(URL, USER, PASS);
    }

    /** 首次运行自动建表 + 写入演示数据（幂等，多线程安全） */
    private static void ensureSchema() throws SQLException {
        if (initialized) return;
        synchronized (INIT_LOCK) {
            if (initialized) return;
            try (Connection c = DriverManager.getConnection(URL, USER, PASS)) {
                if (!tableExists(c, "user")) {
                    runScript(c, "/schema-h2.sql");
                }
                if (countUsers(c) == 0) {
                    runScript(c, "/seed-h2.sql");
                }
                initialized = true;
            } catch (SQLException e) {
                throw new SQLException("初始化本地数据库失败: " + e.getMessage(), e);
            }
        }
    }

    private static boolean tableExists(Connection c, String table) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COUNT(*) FROM INFORMATION_SCHEMA.TABLES WHERE UPPER(TABLE_NAME)=?")) {
            ps.setString(1, table.toUpperCase());
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1) > 0;
            }
        }
    }

    private static int countUsers(Connection c) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement("SELECT COUNT(*) FROM user");
             ResultSet rs = ps.executeQuery()) {
            rs.next();
            return rs.getInt(1);
        }
    }

    private static void runScript(Connection c, String resource) throws SQLException {
        InputStream in = DBUtil.class.getResourceAsStream(resource);
        if (in == null) {
            throw new SQLException("缺少数据库初始化脚本: " + resource);
        }
        try (Reader r = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            org.h2.tools.RunScript.execute(c, r);
        } catch (IOException e) {
            throw new SQLException("读取初始化脚本失败: " + resource, e);
        }
    }

    /** 启动自检：数据库不可用时直接抛出，便于在登录界面给出明确提示 */
    public static void checkConfig() throws SQLException {
        if (INIT_ERROR != null) throw new SQLException(INIT_ERROR);
        ensureSchema();
    }

    /** 当前数据库位置（界面 / 日志提示用） */
    public static String configSource() {
        return "本地数据库 " + new File(dataDir(), DB_NAME + ".mv.db").getAbsolutePath();
    }

    /** 把底层异常翻译成用户能看懂的提示 */
    public static String friendly(Throwable e) {
        String msg = e.getMessage() == null ? e.toString() : e.getMessage();
        if (msg.contains("Database may be already in use")
                || msg.contains("Locked")
                || msg.contains("locked")) {
            return "数据库文件正被占用，请先关闭已经打开的另一个程序窗口。\n\n详细信息: " + msg;
        }
        if (msg.contains("Read-only") || msg.contains("Permission denied")
                || msg.contains("拒绝访问") || msg.contains("无法创建")) {
            return "无法读写本地数据目录，请检查目录权限：\n"
                 + home().getAbsolutePath() + "\n\n详细信息: " + msg;
        }
        return "数据库操作失败: " + msg;
    }

    public static void rollback(Connection c) {
        if (c != null) try { c.rollback(); } catch (Exception ignored) { }
    }

    public static void closeQuietly(Connection c) {
        if (c != null) try { c.close(); } catch (SQLException ignored) { }
    }

    public static void closeQuietly(AutoCloseable c) {
        if (c != null) try { c.close(); } catch (Exception ignored) { }
    }

    /** 转义 LIKE 通配符（% _ 及转义符 ! 本身），防止用户输入干扰匹配；SQL 中需配合 LIKE ? ESCAPE '!' 使用 */
    public static String escapeLike(String s) {
        return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }

    /**
     * SQL 片段：把数据库列文本转义成可安全用于 LIKE 模式的字符串。
     * 用于"把列当作模式"的反向匹配场景（智能匹配），避免列值中的 % / _ 被当成通配符。
     */
    public static String escapeLikeColumn(String column) {
        return "REPLACE(REPLACE(REPLACE(" + column + ", '!', '!!'), '%', '!%'), '_', '!_')";
    }
}
