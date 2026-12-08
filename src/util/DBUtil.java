package util;

import java.io.FileInputStream;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * 数据库连接工具类：读取 db.properties 配置，加载驱动，提供连接。
 */
public class DBUtil {

    private static final String URL;
    private static final String USER;
    private static final String PASS;

    static {
        Properties p = new Properties();
        try (InputStream in0 = DBUtil.class.getResourceAsStream("/db.properties");
             InputStream in = in0 != null ? in0 : new FileInputStream("db.properties")) {
            p.load(in);
        } catch (Exception e) {
            System.err.println("[警告] 读取 db.properties 失败，将使用默认配置: " + e.getMessage());
        }
        URL  = p.getProperty("url",
                "jdbc:mysql://localhost:3306/campus_lost_found?useSSL=false&allowPublicKeyRetrieval=true"
              + "&serverTimezone=Asia/Shanghai&characterEncoding=utf8&useUnicode=true");
        USER = p.getProperty("user", "root");
        PASS = p.getProperty("password", "root");
        try {
            Class.forName("com.mysql.cj.jdbc.Driver");
        } catch (ClassNotFoundException e) {
            try {
                Class.forName("com.mysql.jdbc.Driver"); // 兼容旧版驱动
            } catch (ClassNotFoundException ignored) { }
        }
    }

    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASS);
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

    /** 转义 LIKE 通配符（% _ 及转义符 ! 本身），防止用户输入干扰匹配；SQL 中需配合 LIKE ? ESCAPE '!' 使用 */
    public static String escapeLike(String s) {
        return s.replace("!", "!!").replace("%", "!%").replace("_", "!_");
    }
}
