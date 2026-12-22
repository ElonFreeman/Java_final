package edu.cjsy.labres.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import edu.cjsy.labres.config.AppContext;
import edu.cjsy.labres.domain.Reservation;
import edu.cjsy.labres.service.dto.ReturnResult;
import edu.cjsy.labres.service.dto.TaskSummary;
import edu.cjsy.labres.support.TestContexts;
import edu.cjsy.labres.support.TestDatabase;
import edu.cjsy.labres.support.TestFixture;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("ReservationTaskService 定时任务集成测试（未签到与逾期）")
class SchedulerIntegrationTest {

    private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 22, 10, 0);

    private TestFixture fx;
    private AppContext ctx;

    @BeforeEach
    void setUp() {
        TestDatabase.resetSchema();
        fx = TestFixture.createDefault();
        ctx = TestContexts.at(T0);
    }

    @Test
    @DisplayName("IT-TASK-01 超过签到宽限期标记 NO_SHOW 并扣 10 分，重复执行不重复扣分")
    void noShowIsIdempotent() {
        long noShowId = TestDatabase.insertReservation(fx.studentId(), fx.fixedEquipmentId(),
                T0.minusMinutes(40), T0.minusMinutes(20), "RESERVED", null, null);
        // 开始仅 10 分钟，仍在 15 分钟宽限期内，不应处理
        long withinGraceId = TestDatabase.insertReservation(fx.student2Id(), fx.portableEquipmentId(),
                T0.minusMinutes(10), T0.plusHours(1), "RESERVED", null, null);

        TaskSummary first = ctx.taskService().processDueTasks();
        assertEquals(1, first.noShowProcessed());
        assertEquals(0, first.overdueMarked());
        assertEquals("NO_SHOW", TestDatabase.reservationStatus(noShowId));
        assertEquals("RESERVED", TestDatabase.reservationStatus(withinGraceId));
        assertEquals(90, TestDatabase.creditScore(fx.studentId()));
        assertEquals(1, TestDatabase.count("SELECT COUNT(*) FROM credit_log WHERE user_id = ? AND delta = -10",
                fx.studentId()));
        String reason = TestDatabase.queryOne("SELECT reason FROM credit_log WHERE user_id = ?",
                rs -> rs.next() ? rs.getString(1) : "", fx.studentId());
        assertEquals(true, reason.contains("未签到"));

        // 第二次执行：无候选，不重复扣分
        TaskSummary second = ctx.taskService().processDueTasks();
        assertEquals(0, second.noShowProcessed());
        assertEquals(0, second.overdueMarked());
        assertEquals(90, TestDatabase.creditScore(fx.studentId()));
        assertEquals(1, TestDatabase.count("SELECT COUNT(*) FROM credit_log"));
    }

    @Test
    @DisplayName("IT-TASK-02 超过结束时间的使用中预约标记 OVERDUE，归还时按小时结算扣分")
    void overdueMarkedThenSettledOnReturn() {
        long overdueId = TestDatabase.insertReservation(fx.studentId(), fx.portableEquipmentId(),
                T0.minusHours(2), T0.minusMinutes(55), "IN_USE", T0.minusHours(2), null);
        // 恰好到结束时间的预约尚未逾期
        long boundaryId = TestDatabase.insertReservation(fx.student2Id(), fx.fixedEquipmentId(),
                T0.minusHours(1), T0, "IN_USE", T0.minusHours(1), null);

        TaskSummary first = ctx.taskService().processDueTasks();
        assertEquals(1, first.overdueMarked());
        assertEquals(0, first.noShowProcessed());
        assertEquals("OVERDUE", TestDatabase.reservationStatus(overdueId));
        assertEquals("IN_USE", TestDatabase.reservationStatus(boundaryId));
        // 标记逾期时暂不扣分
        assertEquals(100, TestDatabase.creditScore(fx.studentId()));
        assertEquals(0, TestDatabase.count("SELECT COUNT(*) FROM credit_log"));

        TaskSummary second = ctx.taskService().processDueTasks();
        assertEquals(0, second.overdueMarked());

        // 55 分钟逾期按 1 小时计，便携设备每小时 5 分
        ReturnResult result = ctx.reservationService().finish(fx.studentId(), overdueId);
        assertEquals("COMPLETED", result.reservation().getStatus().name());
        assertEquals(55, result.overdueMinutes());
        assertEquals(-5, result.penalty());
        assertEquals(95, result.creditAfter());
        assertEquals(95, TestDatabase.creditScore(fx.studentId()));
        assertEquals(1, TestDatabase.count("SELECT COUNT(*) FROM credit_log WHERE user_id = ?", fx.studentId()));
        Reservation reloaded = ctx.reservationService().listMine(fx.studentId()).get(0);
        assertEquals("COMPLETED", reloaded.getStatus().name());
    }
}
