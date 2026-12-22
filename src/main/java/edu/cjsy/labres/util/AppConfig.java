package edu.cjsy.labres.util;

import java.io.IOException;
import java.io.InputStream;
import java.util.Properties;

/** 应用配置（读取 classpath 下的 app.properties，可由环境变量覆盖服务端口）。 */
public final class AppConfig {

    private final Properties properties;

    public AppConfig(Properties properties) {
        this.properties = properties;
    }

    public static AppConfig load() {
        Properties props = new Properties();
        try (InputStream in = AppConfig.class.getResourceAsStream("/app.properties")) {
            if (in != null) {
                props.load(in);
            }
        } catch (IOException e) {
            throw new IllegalStateException("读取 app.properties 失败", e);
        }
        return new AppConfig(props);
    }

    public int serverPort() {
        String env = System.getenv("LABRES_SERVER_PORT");
        if (env != null && !env.isBlank()) {
            return Integer.parseInt(env.trim());
        }
        return getInt("server.port", 9527);
    }

    public int graceMinutes() {
        return getInt("reservation.grace.minutes", 15);
    }

    public int taskIntervalSeconds() {
        return getInt("task.interval.seconds", 30);
    }

    public int serverPoolSize() {
        return getInt("server.pool.size", 8);
    }

    public boolean consoleNotification() {
        return Boolean.parseBoolean(properties.getProperty("notification.console", "true"));
    }

    private int getInt(String key, int defaultValue) {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            return defaultValue;
        }
        try {
            return Integer.parseInt(value.trim());
        } catch (NumberFormatException e) {
            return defaultValue;
        }
    }
}
