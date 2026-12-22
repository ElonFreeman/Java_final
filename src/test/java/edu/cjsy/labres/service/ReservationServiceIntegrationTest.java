package edu.cjsy.labres.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.cjsy.labres.config.AppContext;
import edu.cjsy.labres.domain.Admin;
import edu.cjsy.labres.domain.EquipmentStatus;
import edu.cjsy.labres.domain.Reservation;
import edu.cjsy.labres.domain.ReservationStatus;
import edu.cjsy.labres.domain.User;
import edu.cjsy.labres.exception.AuthException;
import edu.cjsy.labres.exception.ConflictException;
import edu.cjsy.labres.exception.PermissionException;
import edu.cjsy.labres.exception.ValidationException;
import edu.cjsy.labres.service.dto.ReturnResult;
import edu.cjsy.labres.support.TestContexts;
import edu.cjsy.labres.support.TestDatabase;
import edu.cjsy.labres.support.TestFixture;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("ReservationService 业务层集成测试（固定时钟）")
class ReservationServiceIntegrationTest {

    private static final LocalDateTime T0 = LocalDateTime.of(2026, 12, 22, 10, 0);
    private static final LocalDateTime DAY = LocalDateTime.of(2026, 12, 23, 0, 0);

    private TestFixture fx;
    private AppContext ctx;

    @BeforeEach
    void setUp() {
        TestDatabase.resetSchema();
        fx = TestFixture.createDefault();
        ctx = TestContexts.at(T0);
    }

    private LocalDateTime slot(int hour, int minute) {
        return DAY.withHour(hour).withMinute(minute);
    }

    @Test
    @DisplayName("IT-RES-01 正常预约：持久化、联表展示信息与查询服务一致")
    void reservePersistsReservation() {
        Reservation saved = ctx.reservationService().reserve(fx.studentId(), fx.fixedEquipmentId(),
                slot(10, 0), slot(12, 0));
        assertNotNull(saved.getId());
        assertEquals(ReservationStatus.RESERVED, saved.getStatus());
        assertEquals("测试student_t1", saved.getUserName());
        assertEquals("测试示波器", saved.getEquipmentName());
        assertEquals("TEST-FIX-01", saved.getAssetCode());
        assertEquals(slot(10, 0), saved.getStartTime());
        assertEquals(slot(12, 0), saved.getEndTime());
        assertEquals(T0, saved.getCreatedAt());
        assertNull(saved.getCheckedInAt());

        assertEquals("RESERVED", TestDatabase.reservationStatus(saved.getId()));
        assertEquals(1, ctx.reservationService().listMine(fx.studentId()).size());
        assertEquals(1, ctx.reservationService().listAll().size());
        assertEquals(1, ctx.equipmentService().listBlockingReservations(fx.fixedEquipmentId()).size());
    }

    @Test
    @DisplayName("IT-RES-02 时段冲突拒绝；相邻时段与其他设备同时段可预约")
    void conflictAndAdjacentSlots() {
        ctx.reservationService().reserve(fx.studentId(), fx.fixedEquipmentId(), slot(10, 0), slot(12, 0));

        ConflictException conflict = assertThrows(ConflictException.class, () ->
                ctx.reservationService().reserve(fx.student2Id(), fx.fixedEquipmentId(), slot(10, 0), slot(12, 0)));
        assertTrue(conflict.getMessage().contains("已被预约"));
        assertThrows(ConflictException.class, () ->
                ctx.reservationService().reserve(fx.student2Id(), fx.fixedEquipmentId(), slot(11, 0), slot(13, 0)));
        assertThrows(ConflictException.class, () ->
                ctx.reservationService().reserve(fx.student2Id(), fx.fixedEquipmentId(), slot(10, 30), slot(11, 30)));

        Reservation before = ctx.reservationService().reserve(fx.student2Id(), fx.fixedEquipmentId(),
                slot(9, 0), slot(10, 0));
        Reservation after = ctx.reservationService().reserve(fx.student2Id(), fx.fixedEquipmentId(),
                slot(12, 0), slot(13, 0));
        assertEquals(ReservationStatus.RESERVED, before.getStatus());
        assertEquals(ReservationStatus.RESERVED, after.getStatus());
        // student2 已有 2 个有效预约，达到上限
        ConflictException limit = assertThrows(ConflictException.class, () ->
                ctx.reservationService().reserve(fx.student2Id(), fx.portableEquipmentId(), slot(14, 0), slot(15, 0)));
        assertTrue(limit.getMessage().contains("上限"));

        Reservation otherEquipment = ctx.reservationService().reserve(fx.teacherId(), fx.portableEquipmentId(),
                slot(10, 0), slot(12, 0));
        assertEquals(fx.portableEquipmentId(), otherEquipment.getEquipmentId());
    }

    @Test
    @DisplayName("IT-RES-03 信用分不足、设备停用与维护时段在业务层被拦截")
    void lowCreditRetiredAndMaintenance() {
        ValidationException credit = assertThrows(ValidationException.class, () ->
                ctx.reservationService().reserve(fx.lowCreditStudentId(), fx.fixedEquipmentId(),
                        slot(10, 0), slot(11, 0)));
        assertTrue(credit.getMessage().contains("信用分"));

        TestDatabase.execute("UPDATE equipment SET status = 'RETIRED' WHERE equipment_id = ?", fx.fixedEquipmentId());
        ConflictException retired = assertThrows(ConflictException.class, () ->
                ctx.reservationService().reserve(fx.studentId(), fx.fixedEquipmentId(), slot(10, 0), slot(11, 0)));
        assertTrue(retired.getMessage().contains("已停用"));

        ctx.adminService().addMaintenance(fx.adminId(), fx.portableEquipmentId(),
                slot(10, 0), slot(12, 0), "例行检修");
        ConflictException maintenance = assertThrows(ConflictException.class, () ->
                ctx.reservationService().reserve(fx.studentId(), fx.portableEquipmentId(), slot(11, 0), slot(13, 0)));
        assertTrue(maintenance.getMessage().contains("维护期"));

        Reservation afterMaintenance = ctx.reservationService().reserve(fx.studentId(),
                fx.portableEquipmentId(), slot(12, 0), slot(14, 0));
        assertEquals(ReservationStatus.RESERVED, afterMaintenance.getStatus());
    }

    @Test
    @DisplayName("IT-RES-04 取消预约：仅本人未开始的 RESERVED 可取消，取消后释放时段")
    void cancelFlow() {
        Reservation saved = ctx.reservationService().reserve(fx.studentId(), fx.fixedEquipmentId(),
                slot(10, 0), slot(12, 0));

        PermissionException forbidden = assertThrows(PermissionException.class, () ->
                ctx.reservationService().cancel(fx.student2Id(), saved.getId()));
        assertTrue(forbidden.getMessage().contains("自己的预约"));

        Reservation cancelled = ctx.reservationService().cancel(fx.studentId(), saved.getId());
        assertEquals(ReservationStatus.CANCELLED, cancelled.getStatus());
        assertEquals(0, ctx.equipmentService().listBlockingReservations(fx.fixedEquipmentId()).size());

        assertThrows(ConflictException.class, () ->
                ctx.reservationService().cancel(fx.studentId(), saved.getId()));

        Reservation reused = ctx.reservationService().reserve(fx.student2Id(), fx.fixedEquipmentId(),
                slot(10, 0), slot(12, 0));
        assertEquals(ReservationStatus.RESERVED, reused.getStatus());

        AppContext atStart = TestContexts.at(slot(10, 0));
        ValidationException started = assertThrows(ValidationException.class, () ->
                atStart.reservationService().cancel(fx.student2Id(), reused.getId()));
        assertTrue(started.getMessage().contains("已开始"));
        assertEquals("RESERVED", TestDatabase.reservationStatus(reused.getId()));
    }

    @Test
    @DisplayName("IT-RES-05 签到时间窗口：开始前拒绝、宽限期内成功、超期拒绝、重复签到拒绝")
    void checkInWindow() {
        Reservation first = ctx.reservationService().reserve(fx.studentId(), fx.fixedEquipmentId(),
                slot(11, 0), slot(12, 0));
        Reservation second = ctx.reservationService().reserve(fx.student2Id(), fx.portableEquipmentId(),
                slot(11, 0), slot(12, 0));

        AppContext tooEarly = TestContexts.at(slot(10, 59));
        ValidationException early = assertThrows(ValidationException.class, () ->
                tooEarly.reservationService().checkIn(fx.studentId(), first.getId()));
        assertTrue(early.getMessage().contains("未到"));

        AppContext inWindow = TestContexts.at(slot(11, 10));
        Reservation checkedIn = inWindow.reservationService().checkIn(fx.studentId(), first.getId());
        assertEquals(ReservationStatus.IN_USE, checkedIn.getStatus());
        assertEquals(slot(11, 10), checkedIn.getCheckedInAt());

        assertThrows(ConflictException.class, () ->
                inWindow.reservationService().checkIn(fx.studentId(), first.getId()));

        AppContext afterGrace = TestContexts.at(slot(11, 16));
        ValidationException late = assertThrows(ValidationException.class, () ->
                afterGrace.reservationService().checkIn(fx.student2Id(), second.getId()));
        assertTrue(late.getMessage().contains("宽限期"));
        assertEquals("RESERVED", TestDatabase.reservationStatus(second.getId()));
    }

    @Test
    @DisplayName("IT-RES-06 按时归还：无扣分、无流水；仅本人可归还；重复归还失败")
    void returnOnTimeWithoutPenalty() {
        Reservation saved = ctx.reservationService().reserve(fx.studentId(), fx.portableEquipmentId(),
                slot(11, 0), slot(12, 0));
        TestContexts.at(slot(11, 0)).reservationService().checkIn(fx.studentId(), saved.getId());

        AppContext atReturn = TestContexts.at(slot(11, 50));
        assertThrows(PermissionException.class, () ->
                atReturn.reservationService().finish(fx.student2Id(), saved.getId()));

        ReturnResult result = atReturn.reservationService().finish(fx.studentId(), saved.getId());
        assertEquals(ReservationStatus.COMPLETED, result.reservation().getStatus());
        assertEquals(slot(11, 50), result.reservation().getReturnedAt());
        assertEquals(0, result.overdueMinutes());
        assertEquals(0, result.penalty());
        assertEquals(100, result.creditAfter());
        assertEquals(100, TestDatabase.creditScore(fx.studentId()));
        assertEquals(0, TestDatabase.count("SELECT COUNT(*) FROM credit_log"));

        assertThrows(ConflictException.class, () ->
                atReturn.reservationService().finish(fx.studentId(), saved.getId()));
        assertEquals(0, TestDatabase.count("SELECT COUNT(*) FROM credit_log"));
    }

    @Test
    @DisplayName("IT-RES-07 逾期归还：便携设备按 5 分/小时扣分并写流水，重复归还不会重复扣分")
    void overdueReturnDeductsOnce() {
        Reservation saved = ctx.reservationService().reserve(fx.studentId(), fx.portableEquipmentId(),
                slot(11, 0), slot(12, 0));
        TestContexts.at(slot(11, 0)).reservationService().checkIn(fx.studentId(), saved.getId());

        AppContext atReturn = TestContexts.at(slot(12, 30));
        ReturnResult result = atReturn.reservationService().finish(fx.studentId(), saved.getId());
        assertEquals(ReservationStatus.COMPLETED, result.reservation().getStatus());
        assertEquals(30, result.overdueMinutes());
        assertEquals(-5, result.penalty());
        assertEquals(95, result.creditAfter());
        assertEquals(95, TestDatabase.creditScore(fx.studentId()));
        assertEquals(1, TestDatabase.count("SELECT COUNT(*) FROM credit_log WHERE user_id = ? AND delta = -5",
                fx.studentId()));
        String reason = TestDatabase.queryOne(
                "SELECT reason FROM credit_log WHERE user_id = ? ORDER BY log_id DESC LIMIT 1",
                rs -> rs.next() ? rs.getString(1) : "", fx.studentId());
        assertTrue(reason.contains("30 分钟"));

        assertThrows(ConflictException.class, () ->
                atReturn.reservationService().finish(fx.studentId(), saved.getId()));
        assertEquals(95, TestDatabase.creditScore(fx.studentId()));
        assertEquals(1, TestDatabase.count("SELECT COUNT(*) FROM credit_log"));
    }

    @Test
    @DisplayName("IT-RES-08 固定设备逾期费率 2 分/小时；信用分不足扣减时下限为 0")
    void fixedRateAndCreditFloor() {
        Reservation saved = ctx.reservationService().reserve(fx.student2Id(), fx.fixedEquipmentId(),
                slot(11, 0), slot(12, 0));
        TestContexts.at(slot(11, 0)).reservationService().checkIn(fx.student2Id(), saved.getId());
        ReturnResult result = TestContexts.at(slot(12, 1)).reservationService()
                .finish(fx.student2Id(), saved.getId());
        assertEquals(1, result.overdueMinutes());
        assertEquals(-2, result.penalty());
        assertEquals(98, result.creditAfter());

        // 信用分仅 3 分，便携设备逾期 2 小时应扣 10 分，实际只能扣 3 分
        long lowId = TestDatabase.insertUser("floor_user", "STUDENT", 3);
        long overdueId = TestDatabase.insertReservation(lowId, fx.portableEquipmentId(),
                slot(9, 0), slot(10, 0), "IN_USE", slot(9, 0), null);
        ReturnResult floor = TestContexts.at(slot(12, 0)).reservationService().finish(lowId, overdueId);
        assertEquals(-3, floor.penalty());
        assertEquals(0, floor.creditAfter());
        assertEquals(0, TestDatabase.creditScore(lowId));
        int floorDelta = TestDatabase.queryOne(
                "SELECT delta FROM credit_log WHERE user_id = ?", rs -> rs.next() ? rs.getInt(1) : 0, lowId);
        assertEquals(-3, floorDelta);
    }

    @Test
    @DisplayName("IT-AUTH-01 登录认证：正确口令成功，错误口令/不存在用户/空参数统一失败")
    void authLogin() {
        AuthService auth = ctx.authService();
        User student = auth.login(fx.studentUsername(), "123456");
        assertEquals(fx.studentId(), student.getId());
        assertEquals("STUDENT", student.role().name());

        User admin = auth.login(fx.adminUsername(), "123456");
        assertInstanceOf(Admin.class, admin);

        AuthException wrong = assertThrows(AuthException.class, () -> auth.login(fx.studentUsername(), "bad-pass"));
        AuthException unknown = assertThrows(AuthException.class, () -> auth.login("ghost_user", "123456"));
        assertEquals("用户名或密码错误", wrong.getMessage());
        assertEquals("用户名或密码错误", unknown.getMessage());
        assertThrows(AuthException.class, () -> auth.login("", "123456"));
        assertThrows(AuthException.class, () -> auth.login(fx.studentUsername(), ""));
    }
}
