package edu.cjsy.labres.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.cjsy.labres.config.AppContext;
import edu.cjsy.labres.exception.BusinessException;
import edu.cjsy.labres.service.dto.ReturnResult;
import edu.cjsy.labres.service.notify.NoopNotificationSender;
import edu.cjsy.labres.support.TestContexts;
import edu.cjsy.labres.support.TestDatabase;
import edu.cjsy.labres.support.TestFixture;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("并发集成测试：预约抢约与归还扣分的线程安全")
class ConcurrencyIntegrationTest {

    @FunctionalInterface
    private interface IndexedAction {
        void run(int index) throws Exception;
    }

    private static final AtomicLong SEQ = new AtomicLong(1000);

    private TestFixture fx;
    private AppContext ctx;

    @BeforeEach
    void setUp() {
        TestDatabase.resetSchema();
        fx = TestFixture.createDefault();
        ctx = new AppContext(TestContexts.testConfig(), Clock.systemDefaultZone(), new NoopNotificationSender());
    }

    private List<String> runConcurrently(int threads, IndexedAction action) throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch startGate = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            final int index = i;
            futures.add(pool.submit(() -> {
                ready.countDown();
                startGate.await();
                try {
                    action.run(index);
                    return "OK";
                } catch (BusinessException e) {
                    return e.getCode();
                } catch (Exception e) {
                    return "ERROR:" + e.getClass().getSimpleName() + ":" + e.getMessage();
                }
            }));
        }
        assertTrue(ready.await(5, TimeUnit.SECONDS), "线程未全部就绪");
        startGate.countDown();
        List<String> results = new ArrayList<>();
        for (Future<String> future : futures) {
            results.add(future.get(30, TimeUnit.SECONDS));
        }
        pool.shutdownNow();
        return results;
    }

    private long countResult(List<String> results, String value) {
        return results.stream().filter(value::equals).count();
    }

    @Test
    @DisplayName("IT-CONC-01 10 个用户并发预约同一设备同一时段，仅 1 人成功")
    void concurrentReserveSameSlotOnlyOneSucceeds() throws Exception {
        List<Long> userIds = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            userIds.add(TestDatabase.insertUser("conc_user_" + i, "STUDENT", 100));
        }
        LocalDateTime start = LocalDate.now().plusDays(1).atTime(10, 0);
        LocalDateTime end = start.plusHours(1);

        List<String> results = runConcurrently(10, index ->
                ctx.reservationService().reserve(userIds.get(index), fx.fixedEquipmentId(), start, end));

        assertEquals(1, countResult(results, "OK"), "结果=" + results);
        assertEquals(9, countResult(results, "CONFLICT"), "结果=" + results);
        assertEquals(1, TestDatabase.count(
                "SELECT COUNT(*) FROM reservation WHERE equipment_id = ? AND status = 'RESERVED'",
                fx.fixedEquipmentId()));
    }

    @Test
    @DisplayName("IT-CONC-02 5 个线程同时归还同一预约：仅 1 次成功，信用分只扣一次")
    void concurrentReturnDeductsOnce() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        long reservationId = TestDatabase.insertReservation(fx.studentId(), fx.portableEquipmentId(),
                now.minusHours(2), now.minusMinutes(50), "IN_USE", now.minusHours(2), null);

        List<String> results = runConcurrently(5, index ->
                ctx.reservationService().finish(fx.studentId(), reservationId));

        assertEquals(1, countResult(results, "OK"), "结果=" + results);
        assertEquals(4, countResult(results, "CONFLICT"), "结果=" + results);
        assertEquals("COMPLETED", TestDatabase.reservationStatus(reservationId));
        assertEquals(95, TestDatabase.creditScore(fx.studentId()));
        assertEquals(1, TestDatabase.count("SELECT COUNT(*) FROM credit_log WHERE user_id = ?", fx.studentId()));
    }

    @Test
    @DisplayName("IT-CONC-03 同一用户两笔逾期预约并发归还：两次扣分均生效（用户行锁避免丢失更新）")
    void concurrentReturnsOnDifferentReservationsKeepBothPenalties() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        long fixedReservation = TestDatabase.insertReservation(fx.studentId(), fx.fixedEquipmentId(),
                now.minusHours(2), now.minusMinutes(50), "IN_USE", now.minusHours(2), null);
        long portableReservation = TestDatabase.insertReservation(fx.studentId(), fx.portableEquipmentId(),
                now.minusHours(2), now.minusMinutes(50), "IN_USE", now.minusHours(2), null);
        long[] ids = {fixedReservation, portableReservation};

        List<String> results = runConcurrently(2, index -> {
            ReturnResult r = ctx.reservationService().finish(fx.studentId(), ids[index]);
            assertEquals(-(index == 0 ? 2 : 5), r.penalty());
        });

        assertEquals(2, countResult(results, "OK"), "结果=" + results);
        assertEquals(93, TestDatabase.creditScore(fx.studentId()));
        assertEquals(2, TestDatabase.count("SELECT COUNT(*) FROM credit_log WHERE user_id = ?", fx.studentId()));
        assertEquals(2, TestDatabase.count(
                "SELECT COUNT(*) FROM reservation WHERE user_id = ? AND status = 'COMPLETED'", fx.studentId()));
    }

    @Test
    @DisplayName("IT-CONC-04 同一用户并发预约不同设备不同时段，有效预约数不得超过角色上限 2 个")
    void concurrentReservationsRespectActiveLimit() throws Exception {
        List<Long> equipmentIds = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            equipmentIds.add(TestDatabase.insertEquipment("CONC-EQ-" + SEQ.incrementAndGet(),
                    "并发测试设备" + i, "仪器", "FIXED", fx.labId(), "AVAILABLE"));
        }
        LocalDateTime base = LocalDate.now().plusDays(1).atTime(10, 0);
        List<String> results = runConcurrently(5, index ->
                ctx.reservationService().reserve(fx.studentId(), equipmentIds.get(index),
                        base.plusHours(index), base.plusHours(index + 1)));

        assertEquals(2, countResult(results, "OK"), "结果=" + results);
        assertEquals(3, countResult(results, "CONFLICT"), "结果=" + results);
        assertEquals(2, TestDatabase.count(
                "SELECT COUNT(*) FROM reservation WHERE user_id = ? AND status IN ('RESERVED','IN_USE','OVERDUE')",
                fx.studentId()));
    }
}
