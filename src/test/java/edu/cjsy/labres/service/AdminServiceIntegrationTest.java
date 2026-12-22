package edu.cjsy.labres.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.cjsy.labres.config.AppContext;
import edu.cjsy.labres.domain.Equipment;
import edu.cjsy.labres.domain.EquipmentStatus;
import edu.cjsy.labres.domain.EquipmentType;
import edu.cjsy.labres.domain.MaintenanceRecord;
import edu.cjsy.labres.domain.ReservationStatus;
import edu.cjsy.labres.domain.User;
import edu.cjsy.labres.exception.ConflictException;
import edu.cjsy.labres.exception.NotFoundException;
import edu.cjsy.labres.exception.PermissionException;
import edu.cjsy.labres.exception.ValidationException;
import edu.cjsy.labres.support.TestContexts;
import edu.cjsy.labres.support.TestDatabase;
import edu.cjsy.labres.support.TestFixture;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("AdminService 管理业务集成测试（权限、设备、维护与信用分）")
class AdminServiceIntegrationTest {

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
    @DisplayName("IT-ADM-01 设备管理：新增、资产编号唯一、参数校验、修改、启停用与权限控制")
    void equipmentManagement() {
        AdminService admin = ctx.adminService();

        PermissionException forbidden = assertThrows(PermissionException.class, () ->
                admin.addEquipment(fx.studentId(), "NEW-EQ-01", "新设备", "仪器",
                        EquipmentType.FIXED, fx.labId()));
        assertTrue(forbidden.getMessage().contains("管理员"));
        assertThrows(PermissionException.class, () -> admin.listUsers(fx.teacherId()));
        assertThrows(PermissionException.class, () -> admin.setEquipmentStatus(fx.studentId(),
                fx.fixedEquipmentId(), EquipmentStatus.RETIRED));

        Equipment created = admin.addEquipment(fx.adminId(), "NEW-EQ-01", "新示波器", "仪器",
                EquipmentType.FIXED, fx.labId());
        assertNotNull(created.getId());
        assertEquals("NEW-EQ-01", created.getAssetCode());
        assertEquals(EquipmentType.FIXED, created.type());
        assertEquals(EquipmentStatus.AVAILABLE, created.getStatus());
        assertEquals("测试实验室", created.getLabName());

        ConflictException duplicate = assertThrows(ConflictException.class, () ->
                admin.addEquipment(fx.adminId(), "NEW-EQ-01", "重复设备", "仪器", EquipmentType.FIXED, fx.labId()));
        assertTrue(duplicate.getMessage().contains("已存在"));
        assertThrows(ValidationException.class, () ->
                admin.addEquipment(fx.adminId(), " ", "缺编号", "仪器", EquipmentType.FIXED, fx.labId()));
        assertThrows(ValidationException.class, () ->
                admin.addEquipment(fx.adminId(), "NEW-EQ-02", "", "仪器", EquipmentType.FIXED, fx.labId()));
        assertThrows(NotFoundException.class, () ->
                admin.addEquipment(fx.adminId(), "NEW-EQ-03", "无实验室", "仪器", EquipmentType.FIXED, 99999L));
        // 新设备默认可用，学生可预约
        var reserved = ctx.reservationService().reserve(fx.studentId(), created.getId(),
                slot(10, 0), slot(11, 0));
        assertEquals(ReservationStatus.RESERVED, reserved.getStatus());

        Equipment updated = admin.updateEquipment(fx.adminId(), created.getId(), "更新后的示波器", "电子仪器",
                fx.labId(), EquipmentStatus.RETIRED);
        assertEquals("更新后的示波器", updated.getName());
        assertEquals("电子仪器", updated.getCategory());
        assertEquals(EquipmentStatus.RETIRED, updated.getStatus());
        assertFalse(updated.isAvailable());
        assertThrows(NotFoundException.class, () -> admin.updateEquipment(fx.adminId(), created.getId(),
                "名称", "类别", 99999L, EquipmentStatus.AVAILABLE));

        Equipment reenabled = admin.setEquipmentStatus(fx.adminId(), created.getId(), EquipmentStatus.AVAILABLE);
        assertEquals(EquipmentStatus.AVAILABLE, reenabled.getStatus());
        var second = ctx.reservationService().reserve(fx.student2Id(), created.getId(),
                slot(12, 0), slot(13, 0));
        assertEquals(ReservationStatus.RESERVED, second.getStatus());

        TestDatabase.execute("UPDATE equipment SET status = 'RETIRED' WHERE equipment_id = ?", fx.portableEquipmentId());
        ConflictException retired = assertThrows(ConflictException.class, () ->
                ctx.reservationService().reserve(fx.studentId(), fx.portableEquipmentId(), slot(12, 0), slot(13, 0)));
        assertTrue(retired.getMessage().contains("已停用"));
    }

    @Test
    @DisplayName("IT-ADM-02 维护登记：参数校验、与预约/维护冲突检测、查询与权限控制")
    void maintenanceManagement() {
        AdminService admin = ctx.adminService();

        assertThrows(ValidationException.class, () -> admin.addMaintenance(fx.adminId(), fx.fixedEquipmentId(),
                T0.minusHours(1), T0, "过去时间"));
        assertThrows(ValidationException.class, () -> admin.addMaintenance(fx.adminId(), fx.fixedEquipmentId(),
                slot(10, 15), slot(11, 0), "未对齐"));
        assertThrows(ValidationException.class, () -> admin.addMaintenance(fx.adminId(), fx.fixedEquipmentId(),
                slot(11, 0), slot(11, 0), "结束不晚于开始"));
        assertThrows(ValidationException.class, () -> admin.addMaintenance(fx.adminId(), fx.fixedEquipmentId(),
                slot(10, 0), slot(11, 0), "  "));
        assertThrows(NotFoundException.class, () -> admin.addMaintenance(fx.adminId(), 99999L,
                slot(10, 0), slot(11, 0), "设备不存在"));
        assertThrows(PermissionException.class, () -> admin.addMaintenance(fx.studentId(), fx.fixedEquipmentId(),
                T0.plusHours(2), T0.plusHours(3), "越权"));

        MaintenanceRecord record = admin.addMaintenance(fx.adminId(), fx.fixedEquipmentId(),
                slot(10, 0), slot(12, 0), "更换探头");
        assertNotNull(record.getId());
        assertEquals("测试示波器", record.getEquipmentName());
        assertEquals("测试admin_t", record.getAdminName());
        assertEquals("更换探头", record.getReason());

        ConflictException duplicate = assertThrows(ConflictException.class, () ->
                admin.addMaintenance(fx.adminId(), fx.fixedEquipmentId(), slot(11, 0), slot(13, 0), "重叠维护"));
        assertTrue(duplicate.getMessage().contains("已存在维护记录"));

        // 有效预约 13:00-14:00 不允许被维护时段覆盖
        ctx.reservationService().reserve(fx.studentId(), fx.fixedEquipmentId(), slot(13, 0), slot(14, 0));
        ConflictException booked = assertThrows(ConflictException.class, () ->
                admin.addMaintenance(fx.adminId(), fx.fixedEquipmentId(), slot(13, 30), slot(15, 0), "冲突维护"));
        assertTrue(booked.getMessage().contains("有效预约"));

        MaintenanceRecord adjacent = admin.addMaintenance(fx.adminId(), fx.fixedEquipmentId(),
                slot(12, 0), slot(13, 0), "相邻维护");
        assertNotNull(adjacent.getId());

        assertEquals(2, admin.listAllMaintenance(fx.adminId()).size());
        assertThrows(PermissionException.class, () -> admin.listAllMaintenance(fx.teacherId()));
    }

    @Test
    @DisplayName("IT-ADM-03 信用分调整：增减、上限截断、流水记录、边界校验与权限控制")
    void creditAdjustment() {
        AdminService admin = ctx.adminService();

        User first = admin.adjustCredit(fx.adminId(), fx.studentId(), -10, "违规操作");
        assertEquals(90, first.getCreditScore());
        assertEquals(90, TestDatabase.creditScore(fx.studentId()));
        int delta = TestDatabase.queryOne(
                "SELECT delta FROM credit_log WHERE user_id = ? ORDER BY log_id DESC LIMIT 1",
                rs -> rs.next() ? rs.getInt(1) : 0, fx.studentId());
        assertEquals(-10, delta);
        String reason = TestDatabase.queryOne(
                "SELECT reason FROM credit_log WHERE user_id = ? ORDER BY log_id DESC LIMIT 1",
                rs -> rs.next() ? rs.getString(1) : "", fx.studentId());
        assertTrue(reason.contains("管理员调整") && reason.contains("违规操作"));

        // 90 + 15 超过 100，按上限截断，实际只加 10
        User capped = admin.adjustCredit(fx.adminId(), fx.studentId(), 15, "恢复信用");
        assertEquals(100, capped.getCreditScore());
        int cappedDelta = TestDatabase.queryOne(
                "SELECT delta FROM credit_log WHERE user_id = ? ORDER BY log_id DESC LIMIT 1",
                rs -> rs.next() ? rs.getInt(1) : 0, fx.studentId());
        assertEquals(10, cappedDelta);

        ValidationException noChange = assertThrows(ValidationException.class, () ->
                admin.adjustCredit(fx.adminId(), fx.studentId(), 5, "已达上限"));
        assertTrue(noChange.getMessage().contains("未发生变化"));
        assertThrows(ValidationException.class, () -> admin.adjustCredit(fx.adminId(), fx.studentId(), 0, "零"));
        assertThrows(ValidationException.class, () -> admin.adjustCredit(fx.adminId(), fx.studentId(), -5, " "));
        assertThrows(NotFoundException.class, () -> admin.adjustCredit(fx.adminId(), 99999L, -5, "无此人"));
        assertThrows(PermissionException.class, () -> admin.adjustCredit(fx.studentId(), fx.studentId(), 5, "越权"));

        // 扣到 55 后信用分低于 60，预约被拦截
        admin.adjustCredit(fx.adminId(), fx.studentId(), -45, "多次违规");
        assertEquals(55, TestDatabase.creditScore(fx.studentId()));
        ValidationException credit = assertThrows(ValidationException.class, () ->
                ctx.reservationService().reserve(fx.studentId(), fx.fixedEquipmentId(), slot(10, 0), slot(11, 0)));
        assertTrue(credit.getMessage().contains("信用分"));

        assertEquals(3, admin.listCreditLogs(fx.adminId(), fx.studentId()).size());
        assertThrows(PermissionException.class, () -> admin.listCreditLogs(fx.teacherId(), fx.studentId()));
        assertEquals(5, admin.listUsers(fx.adminId()).size());
    }
}
