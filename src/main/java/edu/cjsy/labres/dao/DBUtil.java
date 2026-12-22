package edu.cjsy.labres.dao;

import java.io.IOException;
import java.io.InputStream;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * JDBC 连接工具：从 classpath 的 db.properties 读取连接参数，
 * 支持环境变量 LABRES_DB_URL / LABRES_DB_USER / LABRES_DB_PASSWORD 覆盖。
 */
public final class DBUtil {

    private static final String URL;
    private static final String USERNAME;
    private static final String PASSWORD;

    static {
        Properties props = new Properties();
        try (InputStream in = DBUtil.class.getClassLoader().getResourceAsStream("db.properties")) {
            if (in == null) {
                throw new IllegalStateException("未找到 db.properties");
            }
            props.load(in);
        } catch (IOException e) {
            throw new IllegalStateException("读取 db.properties 失败", e);
        }
        URL = envOr("LABRES_DB_URL", props.getProperty("db.url"));
        USERNAME = envOr("LABRES_DB_USER", props.getProperty("db.username"));
        PASSWORD = envOr("LABRES_DB_PASSWORD", props.getProperty("db.password"));
        String driver = props.getProperty("db.driver", "com.mysql.cj.jdbc.Driver");
        try {
            Class.forName(driver);
        } catch (ClassNotFoundException e) {
            throw new IllegalStateException("未找到 JDBC 驱动：" + driver, e);
        }
    }

    private DBUtil() {
    }

    /** 每次调用返回一条新的物理连接，调用方负责 try-with-resources 关闭。 */
    public static Connection getConnection() throws SQLException {
        return DriverManager.getConnection(URL, USERNAME, PASSWORD);
    }

    private static String envOr(String key, String fallback) {
        String value = System.getenv(key);
        return (value == null || value.isBlank()) ? fallback : value;
    }
}
