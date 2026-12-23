package edu.cjsy.labres.util;

import edu.cjsy.labres.exception.ValidationException;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;

/** 时间处理工具：统一分钟精度格式、半小时对齐判断与区间重叠判断。 */
public final class TimeUtil {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT);

    private TimeUtil() {
    }

    public static String format(LocalDateTime time) {
        return time == null ? "" : time.format(FORMATTER);
    }

    public static LocalDateTime parse(String text) {
        if (text == null || text.isBlank()) {
            throw new ValidationException("时间不能为空，格式应为 yyyy-MM-dd HH:mm");
        }
        try {
            return LocalDateTime.parse(text.trim(), FORMATTER);
        } catch (DateTimeParseException e) {
            throw new ValidationException("时间格式应为 yyyy-MM-dd HH:mm，当前值：" + text);
        }
    }

    /** 是否为整点或半点（秒、纳秒为 0）。 */
    public static boolean isHalfHourAligned(LocalDateTime time) {
        return time != null && time.getMinute() % 30 == 0 && time.getSecond() == 0 && time.getNano() == 0;
    }

    /** 半开区间 [start1, end1) 与 [start2, end2) 是否重叠（端点相接不算重叠）。 */
    public static boolean overlaps(LocalDateTime start1, LocalDateTime end1,
                                   LocalDateTime start2, LocalDateTime end2) {
        return start1.isBefore(end2) && start2.isBefore(end1);
    }

    public static long minutesBetween(LocalDateTime from, LocalDateTime to) {
        return Duration.between(from, to).toMinutes();
    }
}
