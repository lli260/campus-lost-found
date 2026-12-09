package util;

import java.io.File;
import java.io.FileInputStream;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * 数据库连接工具类：读取 db.properties 配置，加载驱动，提供连接。
 *
 * 改进（对应"改进配置加载失败行为"）：
 * - 配置文件缺失 / 关键项缺失时不再静默回退到 root/root，而是给出明确的错误提示，
 *   指出配置文件位置，避免连上一个"看起来能用但其实是错的"数据库；
 * - 驱动加载失败不再被吞掉；
 * - 支持用系统属性覆盖：-Dcampus.db.url / -Dcampus.db.user / -Dcampus.db.password
 *   （测试库即通过该方式接入，避免误连正式库）。
 */
public class DBUtil {

    private static final String URL;
    private static final String USER;
    private static final String PASS;
    /** 配置来源说明（用于错误提示） */
    private static final String SOURCE;
    /** 配置或驱动加载失败时的原因；为 null 表示一切正常 */
    private static final String INIT_ERROR;

    static {
        Properties p = new Properties();
        String source = null;
        String error = null;

        try (InputStream in0 = DBUtil.class.getResourceAsStream("/db.properties")) {
            if (in0 != null) {
                p.load(in0);
                source = "类路径 /db.properties";
            } else {
                File f = new File("db.properties");
                if (f.isFile()) {
                    try (InputStream in = new FileInputStream(f)) {
                        p.load(in);
                        source = f.getAbsolutePath();
                    }
                }
            }
        } catch (Exception e) {
            error = "读取 db.properties 失败: " + e.getMessage();
        }

        String url = System.getProperty("campus.db.url", p.getProperty("url"));
        String user = System.getProperty("campus.db.user", p.getProperty("user"));
        String pass = System.getProperty("campus.db.password", p.getProperty("password"));
        if (System.getProperty("campus.db.url") != null) source = "系统属性 campus.db.*";

        if (error == null && source == null) {
            error = "未找到数据库配置文件 db.properties（已尝试类路径与当前工作目录 "
                  + new File(".").getAbsolutePath() + "）";
        } else if (error == null && (url == null || url.trim().isEmpty()
                || user == null || user.trim().isEmpty())) {
            error = "db.properties 缺少必要的 url / user 配置（来源: " + source + "）";
        }

        String driverError = null;
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            try {
                Class.forName("com.mysql.jdbc.Driver");   // 兼容旧版驱动
            } catch (ClassNotFoundException ignored) {
                driverError = "未找到 MySQL JDBC 驱动，请确认 lib/ 下已放入 mysql-connector-j.jar";
            }
        }
        if (error == null) error = driverError;

        URL = url;
        USER = user;
        PASS = pass;
        SOURCE = source;
        INIT_ERROR = error;
    }

    public static Connection getConnection() throws SQLException {
        if (INIT_ERROR != null) {
            throw new SQLException(INIT_ERROR
                    + "\n请在项目根目录创建 db.properties，内容示例：\n"
                    + "url=jdbc:mysql://localhost:3306/campus_lost_found?...\n"
                    + "user=root\npassword=你的密码");
        }
        return DriverManager.getConnection(URL, USER, PASS);
    }

    /** 启动自检：配置有问题时直接抛出，便于在登录界面给出明确提示 */
    public static void checkConfig() throws SQLException {
        if (INIT_ERROR != null) throw new SQLException(INIT_ERROR);
    }

    /** 当前配置来源（界面提示用） */
    public static String configSource() {
        return SOURCE == null ? "未找到配置" : SOURCE;
    }

    /** 把底层异常翻译成用户能看懂的提示 */
    public static String friendly(Throwable e) {
        String msg = e.getMessage() == null ? e.toString() : e.getMessage();
        if (msg.contains("Communications link") || msg.contains("Connection refused")
                || msg.contains("Access denied") || msg.contains("Unknown database")) {
            return "无法连接数据库，请检查：\n"
                 + "1. MySQL 服务是否已启动\n"
                 + "2. db.properties 中 url / user / password 是否正确\n"
                 + "3. 是否已执行 sql/schema.sql 完成初始化\n\n"
                 + "详细信息: " + msg;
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
