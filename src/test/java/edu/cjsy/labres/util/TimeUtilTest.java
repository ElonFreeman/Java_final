package edu.cjsy.labres.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.cjsy.labres.exception.ValidationException;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("TimeUtil 时间工具单元测试")
class TimeUtilTest {

    @Test
    @DisplayName("UT-TIME-01 格式化与解析互逆，非法格式抛出校验异常")
    void formatAndParse() {
        LocalDateTime time = LocalDateTime.of(2026, 12, 23, 9, 30);
        assertEquals("2026-12-23 09:30", TimeUtil.format(time));
        assertEquals(time, TimeUtil.parse("2026-12-23 09:30"));
        assertThrows(ValidationException.class, () -> TimeUtil.parse("2026/12/23 09:30"));
        assertThrows(ValidationException.class, () -> TimeUtil.parse("2026-12-23"));
        assertThrows(ValidationException.class, () -> TimeUtil.parse("2026-02-30 09:30"));
        assertThrows(ValidationException.class, () -> TimeUtil.parse(""));
        assertThrows(ValidationException.class, () -> TimeUtil.parse(null));
    }

    @Test
    @DisplayName("UT-TIME-02 半小时对齐判断")
    void halfHourAlignment() {
        assertTrue(TimeUtil.isHalfHourAligned(LocalDateTime.of(2026, 12, 23, 9, 0)));
        assertTrue(TimeUtil.isHalfHourAligned(LocalDateTime.of(2026, 12, 23, 9, 30)));
        assertFalse(TimeUtil.isHalfHourAligned(LocalDateTime.of(2026, 12, 23, 9, 15)));
        assertFalse(TimeUtil.isHalfHourAligned(LocalDateTime.of(2026, 12, 23, 9, 0, 1)));
        assertFalse(TimeUtil.isHalfHourAligned(null));
    }

    @Test
    @DisplayName("UT-TIME-03 区间重叠：部分重叠/包含/相同为真，相邻与分离为假")
    void overlapRules() {
        LocalDateTime base = LocalDateTime.of(2026, 12, 23, 10, 0);
        assertTrue(TimeUtil.overlaps(base, base.plusHours(2), base.plusHours(1), base.plusHours(3)));
        assertTrue(TimeUtil.overlaps(base, base.plusHours(4), base.plusHours(1), base.plusHours(2)));
        assertTrue(TimeUtil.overlaps(base, base.plusHours(2), base, base.plusHours(2)));
        assertFalse(TimeUtil.overlaps(base, base.plusHours(2), base.plusHours(2), base.plusHours(3)));
        assertFalse(TimeUtil.overlaps(base, base.plusHours(2), base.plusHours(3), base.plusHours(4)));
    }
}
