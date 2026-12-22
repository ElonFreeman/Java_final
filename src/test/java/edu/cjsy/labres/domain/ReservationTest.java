package edu.cjsy.labres.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.cjsy.labres.exception.ConflictException;
import edu.cjsy.labres.exception.ValidationException;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Reservation 实体状态迁移与逾期计算单元测试")
class ReservationTest {

    private static final LocalDateTime START = LocalDateTime.of(2026, 12, 23, 10, 0);
    private static final LocalDateTime END = LocalDateTime.of(2026, 12, 23, 12, 0);
    private static final LocalDateTime CREATED = LocalDateTime.of(2026, 12, 22, 9, 0);

    private Reservation reservation;

    @BeforeEach
    void setUp() {
        reservation = Reservation.create(10L, 20L, START, END, CREATED);
    }

    @Test
    @DisplayName("UT-RES-01 新建预约为 RESERVED 状态并保留时间与归属")
    void createInitialState() {
        assertEquals(ReservationStatus.RESERVED, reservation.getStatus());
        assertNotNull(reservation.getCreatedAt());
        assertEquals(START, reservation.getStartTime());
        assertEquals(END, reservation.getEndTime());
        assertTrue(reservation.isOwnedBy(10L));
        assertFalse(reservation.isOwnedBy(11L));
        assertFalse(reservation.isOwnedBy(null));
        assertTrue(reservation.isBlocking());
    }

    @Test
    @DisplayName("UT-RES-02 签到窗口：开始前拒绝、宽限期内成功、超过宽限期拒绝、重复签到拒绝")
    void checkInWindow() {
        assertThrows(ValidationException.class, () -> reservation.checkIn(START.minusMinutes(1), 15));
        reservation.checkIn(START.plusMinutes(15), 15);
        assertEquals(ReservationStatus.IN_USE, reservation.getStatus());
        assertEquals(START.plusMinutes(15), reservation.getCheckedInAt());
        assertThrows(ConflictException.class, () -> reservation.checkIn(START.plusMinutes(1), 15));

        Reservation late = Reservation.create(10L, 20L, START, END, CREATED);
        ValidationException ex = assertThrows(ValidationException.class,
                () -> late.checkIn(START.plusMinutes(16), 15));
        assertTrue(ex.getMessage().contains("宽限期"));
        assertEquals(ReservationStatus.RESERVED, late.getStatus());
    }

    @Test
    @DisplayName("UT-RES-03 取消规则：仅未开始的 RESERVED 可取消")
    void cancelRules() {
        reservation.cancel(START.minusSeconds(1));
        assertEquals(ReservationStatus.CANCELLED, reservation.getStatus());
        assertFalse(reservation.isBlocking());
        assertThrows(ConflictException.class, () -> reservation.cancel(START.minusMinutes(5)));

        Reservation started = Reservation.create(10L, 20L, START, END, CREATED);
        assertThrows(ValidationException.class, () -> started.cancel(START));
        assertEquals(ReservationStatus.RESERVED, started.getStatus());
    }

    @Test
    @DisplayName("UT-RES-04 归还规则：使用中与已逾期可归还，其他状态拒绝")
    void finishRules() {
        assertThrows(ConflictException.class, () -> reservation.finish(END));

        reservation.checkIn(START, 15);
        reservation.finish(END.minusMinutes(10));
        assertEquals(ReservationStatus.COMPLETED, reservation.getStatus());
        assertEquals(END.minusMinutes(10), reservation.getReturnedAt());
        assertThrows(ConflictException.class, () -> reservation.finish(END));

        Reservation overdue = Reservation.create(10L, 20L, START, END, CREATED);
        overdue.checkIn(START, 15);
        overdue.markOverdue();
        overdue.finish(END.plusMinutes(30));
        assertEquals(ReservationStatus.COMPLETED, overdue.getStatus());
    }

    @Test
    @DisplayName("UT-RES-05 定时任务状态迁移：markNoShow 仅 RESERVED，markOverdue 仅 IN_USE")
    void taskTransitions() {
        reservation.markNoShow();
        assertEquals(ReservationStatus.NO_SHOW, reservation.getStatus());
        assertFalse(reservation.isBlocking());
        assertThrows(ConflictException.class, reservation::markNoShow);
        assertThrows(ConflictException.class, reservation::markOverdue);

        Reservation inUse = Reservation.create(10L, 20L, START, END, CREATED);
        assertThrows(ConflictException.class, inUse::markOverdue);
        inUse.checkIn(START, 15);
        inUse.markOverdue();
        assertEquals(ReservationStatus.OVERDUE, inUse.getStatus());
        assertTrue(inUse.isBlocking());
        assertThrows(ConflictException.class, inUse::markOverdue);
    }

    @Test
    @DisplayName("UT-RES-06 逾期分钟数与区间重叠判断")
    void overdueMinutesAndOverlap() {
        assertEquals(0, reservation.overdueMinutes(END.minusHours(1)));
        assertEquals(0, reservation.overdueMinutes(END));
        assertEquals(1, reservation.overdueMinutes(END.plusMinutes(1)));
        assertEquals(61, reservation.overdueMinutes(END.plusMinutes(61)));

        assertTrue(reservation.overlaps(START.plusHours(1), END.plusHours(1)));
        assertTrue(reservation.overlaps(START.minusHours(1), START.plusMinutes(1)));
        assertFalse(reservation.overlaps(END, END.plusHours(1)));
        assertFalse(reservation.overlaps(START.minusHours(1), START));
    }
}
