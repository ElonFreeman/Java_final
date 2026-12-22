package edu.cjsy.labres.service.policy;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.cjsy.labres.domain.Admin;
import edu.cjsy.labres.domain.Equipment;
import edu.cjsy.labres.domain.EquipmentStatus;
import edu.cjsy.labres.domain.FixedEquipment;
import edu.cjsy.labres.domain.Lab;
import edu.cjsy.labres.domain.MaintenanceRecord;
import edu.cjsy.labres.domain.PortableEquipment;
import edu.cjsy.labres.domain.Reservation;
import edu.cjsy.labres.domain.ReservationStatus;
import edu.cjsy.labres.domain.Student;
import edu.cjsy.labres.domain.Teacher;
import edu.cjsy.labres.domain.User;
import edu.cjsy.labres.exception.ConflictException;
import edu.cjsy.labres.exception.ValidationException;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("DefaultReservationPolicy 预约规则单元测试")
class DefaultReservationPolicyTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 22, 10, 0);

    private final DefaultReservationPolicy policy = new DefaultReservationPolicy();
    private User student;
    private User teacher;
    private User admin;
    private Lab lab;
    private Equipment fixed;
    private Equipment portable;

    @BeforeEach
    void setUp() {
        student = new Student(1L, "s1", "h", "学生甲", "计科", 100);
        teacher = new Teacher(2L, "t1", "h", "教师甲", "计科", 100);
        admin = new Admin(3L, "a1", "h", "管理员", "中心", 100);
        lab = new Lab(1L, "测试实验室", "实验楼T", "T101", LocalTime.of(8, 0), LocalTime.of(22, 0));
        fixed = new FixedEquipment(10L, "F-01", "示波器", "仪器", 1L, EquipmentStatus.AVAILABLE);
        portable = new PortableEquipment(11L, "P-01", "投影仪", "多媒体", 1L, EquipmentStatus.AVAILABLE);
    }

    private ReservationContext ctx(User user, Equipment equipment, LocalDateTime start, LocalDateTime end) {
        return new ReservationContext(user, equipment, lab, start, end, NOW, List.of(), List.of(), 0);
    }

    private LocalDateTime at(int day, int hour, int minute) {
        return LocalDateTime.of(2026, 12, day, hour, minute);
    }

    private void assertValidation(Runnable action, String expectedMessagePart) {
        ValidationException ex = assertThrows(ValidationException.class, action::run);
        assertTrue(ex.getMessage().contains(expectedMessagePart), "实际提示：" + ex.getMessage());
    }

    private void assertConflict(Runnable action, String expectedMessagePart) {
        ConflictException ex = assertThrows(ConflictException.class, action::run);
        assertTrue(ex.getMessage().contains(expectedMessagePart), "实际提示：" + ex.getMessage());
    }

    @Test
    @DisplayName("UT-POL-01 合法预约通过校验")
    void validReservationPasses() {
        assertDoesNotThrow(() -> policy.validate(ctx(student, fixed, at(23, 10, 0), at(23, 12, 0))));
        assertDoesNotThrow(() -> policy.validate(ctx(teacher, portable, at(25, 10, 0), at(25, 14, 0))));
        assertDoesNotThrow(() -> policy.validate(ctx(admin, portable, at(23, 8, 0), at(23, 20, 0))));
    }

    @Test
    @DisplayName("UT-POL-02 设备停用不可预约；空时间与结束早于开始被拒绝")
    void equipmentStatusAndBasicTimeChecks() {
        Equipment retired = new FixedEquipment(12L, "F-02", "坏设备", "仪器", 1L, EquipmentStatus.RETIRED);
        assertConflict(() -> policy.validate(ctx(student, retired, at(23, 10, 0), at(23, 11, 0))), "已停用");

        assertValidation(() -> policy.validate(ctx(student, fixed, null, at(23, 11, 0))), "不能为空");
        assertValidation(() -> policy.validate(ctx(student, fixed, at(23, 11, 0), null)), "不能为空");
        assertValidation(() -> policy.validate(ctx(student, fixed, at(23, 11, 0), at(23, 11, 0))), "晚于");
        assertValidation(() -> policy.validate(ctx(student, fixed, at(23, 11, 0), at(23, 10, 30))), "晚于");
    }

    @Test
    @DisplayName("UT-POL-03 时间必须 30 分钟对齐且不能早于当前时间")
    void alignmentAndPastChecks() {
        assertValidation(() -> policy.validate(ctx(student, fixed, at(23, 10, 15), at(23, 11, 0))), "30 分钟");
        assertValidation(() -> policy.validate(ctx(student, fixed, at(23, 10, 0), at(23, 11, 45))), "30 分钟");
        assertValidation(() -> policy.validate(ctx(student, fixed, at(22, 9, 0), at(22, 10, 0))), "过去");
        assertValidation(() -> policy.validate(ctx(student, fixed, at(22, 9, 30), at(22, 10, 30))), "过去");
    }

    @Test
    @DisplayName("UT-POL-04 必须同一天且在实验室开放时段内")
    void sameDayAndLabOpenHours() {
        assertValidation(() -> policy.validate(ctx(student, fixed, at(23, 21, 0), at(24, 9, 0))), "同一天");
        assertValidation(() -> policy.validate(ctx(student, fixed, at(23, 7, 30), at(23, 9, 0))), "开放时段");
        assertValidation(() -> policy.validate(ctx(student, fixed, at(23, 21, 0), at(23, 22, 30))), "开放时段");
        assertDoesNotThrow(() -> policy.validate(ctx(student, fixed, at(23, 8, 0), at(23, 9, 0))));
        assertDoesNotThrow(() -> policy.validate(ctx(student, fixed, at(23, 21, 0), at(23, 22, 0))));
    }

    @Test
    @DisplayName("UT-POL-05 提前天数限制按角色生效（多态）")
    void advanceDaysByRole() {
        assertValidation(() -> policy.validate(ctx(student, fixed, at(25, 10, 30), at(25, 11, 30))), "提前 3 天");
        assertDoesNotThrow(() -> policy.validate(ctx(student, fixed, at(25, 10, 0), at(25, 11, 0))));

        assertDoesNotThrow(() -> policy.validate(ctx(teacher, fixed, at(28, 10, 0), at(28, 11, 0))));
        assertValidation(() -> policy.validate(ctx(teacher, fixed, at(30, 10, 0), at(30, 11, 0))), "提前 7 天");

        assertDoesNotThrow(() -> policy.validate(ctx(admin, fixed, at(23, 10, 0), at(23, 12, 0))));
    }

    @Test
    @DisplayName("UT-POL-06 时长上限取用户配额与设备上限的较小值（多态）")
    void durationLimitUsesRoleAndEquipment() {
        // 学生单次上限 4 小时，固定设备 8 小时 → 取 4 小时
        assertValidation(() -> policy.validate(ctx(student, fixed, at(23, 10, 0), at(23, 15, 0))), "4 小时");
        assertDoesNotThrow(() -> policy.validate(ctx(student, fixed, at(23, 10, 0), at(23, 14, 0))));
        // 教师 8 小时，固定设备 8 小时 → 可约 5 小时
        assertDoesNotThrow(() -> policy.validate(ctx(teacher, fixed, at(23, 10, 0), at(23, 15, 0))));
        // 管理员 12 小时，便携设备 12 小时 → 13 小时被设备上限拒绝
        assertValidation(() -> policy.validate(ctx(admin, portable, at(23, 8, 0), at(23, 21, 0))), "12 小时");
    }

    @Test
    @DisplayName("UT-POL-07 信用分门槛：低于 60 拒绝，恰好 60 允许")
    void creditThreshold() {
        User low = new Student(4L, "s4", "h", "低信用", "计科", 59);
        assertValidation(() -> policy.validate(ctx(low, fixed, at(23, 10, 0), at(23, 11, 0))), "信用分");
        User threshold = new Student(5L, "s5", "h", "临界信用", "计科", 60);
        assertDoesNotThrow(() -> policy.validate(ctx(threshold, fixed, at(23, 10, 0), at(23, 11, 0))));
    }

    @Test
    @DisplayName("UT-POL-08 有效预约数量达到上限被拒绝")
    void activeReservationLimit() {
        ReservationContext full = new ReservationContext(student, fixed, lab, at(23, 10, 0), at(23, 11, 0),
                NOW, List.of(), List.of(), 2);
        assertConflict(() -> policy.validate(full), "上限");
        ReservationContext notFull = new ReservationContext(student, fixed, lab, at(23, 10, 0), at(23, 11, 0),
                NOW, List.of(), List.of(), 1);
        assertDoesNotThrow(() -> policy.validate(notFull));
    }

    @Test
    @DisplayName("UT-POL-09 维护时段：重叠拒绝，相邻通过")
    void maintenanceConflicts() {
        MaintenanceRecord maintenance = new MaintenanceRecord(1L, 10L, 3L,
                at(23, 11, 0), at(23, 12, 0), "固件升级", NOW);
        ReservationContext overlap = new ReservationContext(student, fixed, lab, at(23, 10, 30), at(23, 11, 30),
                NOW, List.of(), List.of(maintenance), 0);
        assertConflict(() -> policy.validate(overlap), "维护期");

        ReservationContext adjacentBefore = new ReservationContext(student, fixed, lab, at(23, 10, 0), at(23, 11, 0),
                NOW, List.of(), List.of(maintenance), 0);
        assertDoesNotThrow(() -> policy.validate(adjacentBefore));

        ReservationContext adjacentAfter = new ReservationContext(student, fixed, lab, at(23, 12, 0), at(23, 13, 0),
                NOW, List.of(), List.of(maintenance), 0);
        assertDoesNotThrow(() -> policy.validate(adjacentAfter));
    }

    @Test
    @DisplayName("UT-POL-10 已有预约冲突：重叠/包含拒绝，相邻与已取消/已完成通过")
    void existingReservationConflicts() {
        Reservation reserved = Reservation.create(2L, 10L, at(23, 10, 0), at(23, 12, 0), NOW);

        ReservationContext overlapping = new ReservationContext(student, fixed, lab, at(23, 11, 0), at(23, 13, 0),
                NOW, List.of(reserved), List.of(), 0);
        assertConflict(() -> policy.validate(overlapping), "已被预约");

        ReservationContext contained = new ReservationContext(student, fixed, lab, at(23, 10, 30), at(23, 11, 30),
                NOW, List.of(reserved), List.of(), 0);
        assertConflict(() -> policy.validate(contained), "已被预约");

        ReservationContext adjacent = new ReservationContext(student, fixed, lab, at(23, 12, 0), at(23, 13, 0),
                NOW, List.of(reserved), List.of(), 0);
        assertDoesNotThrow(() -> policy.validate(adjacent));

        Reservation cancelled = new Reservation(2L, 2L, 10L, at(23, 10, 0), at(23, 12, 0),
                ReservationStatus.CANCELLED, null, null, NOW);
        ReservationContext cancelledCtx = new ReservationContext(student, fixed, lab, at(23, 11, 0), at(23, 13, 0),
                NOW, List.of(cancelled), List.of(), 0);
        assertDoesNotThrow(() -> policy.validate(cancelledCtx));

        Reservation noShow = new Reservation(3L, 2L, 10L, at(23, 10, 0), at(23, 12, 0),
                ReservationStatus.NO_SHOW, null, null, NOW);
        ReservationContext noShowCtx = new ReservationContext(student, fixed, lab, at(23, 11, 0), at(23, 13, 0),
                NOW, List.of(noShow), List.of(), 0);
        assertDoesNotThrow(() -> policy.validate(noShowCtx));
    }
}
