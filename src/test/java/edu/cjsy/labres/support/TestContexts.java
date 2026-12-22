package edu.cjsy.labres.support;

import edu.cjsy.labres.config.AppContext;
import edu.cjsy.labres.service.notify.NoopNotificationSender;
import edu.cjsy.labres.util.AppConfig;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.Properties;

/** 测试用应用上下文：可注入固定时钟，关闭控制台通知。 */
public final class TestContexts {

    public static final ZoneId ZONE = ZoneId.systemDefault();

    private TestContexts() {
    }

    public static AppConfig testConfig() {
        Properties props = new Properties();
        props.setProperty("server.port", "0");
        props.setProperty("server.pool.size", "8");
        props.setProperty("reservation.grace.minutes", "15");
        props.setProperty("task.interval.seconds", "3600");
        props.setProperty("notification.console", "false");
        return new AppConfig(props);
    }

    public static AppContext at(LocalDateTime fixedTime) {
        Clock clock = Clock.fixed(fixedTime.atZone(ZONE).toInstant(), ZONE);
        return new AppContext(testConfig(), clock, new NoopNotificationSender());
    }
}
