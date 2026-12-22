package edu.cjsy.labres.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("领域模型：用户与设备继承多态单元测试")
class DomainModelTest {

    @Test
    @DisplayName("UT-DOM-01 三种用户子类的角色与预约配额（多态）")
    void userSubclassesHaveDifferentQuotas() {
        User student = new Student(1L, "s", "h", "学生", "计科", 100);
        User teacher = new Teacher(2L, "t", "h", "教师", "计科", 100);
        User admin = new Admin(3L, "a", "h", "管理员", "信息中心", 100);

        assertEquals(Role.STUDENT, student.role());
        assertEquals(4, student.maxReservationHours());
        assertEquals(2, student.maxActiveReservations());
        assertEquals(3, student.maxAdvanceDays());
        assertEquals(60, student.minCreditToReserve());

        assertEquals(Role.TEACHER, teacher.role());
        assertEquals(8, teacher.maxReservationHours());
        assertEquals(4, teacher.maxActiveReservations());
        assertEquals(7, teacher.maxAdvanceDays());
        assertEquals(60, teacher.minCreditToReserve());

        assertEquals(Role.ADMIN, admin.role());
        assertEquals(12, admin.maxReservationHours());
        assertEquals(10, admin.maxActiveReservations());
        assertEquals(30, admin.maxAdvanceDays());
        assertEquals(0, admin.minCreditToReserve());
    }

    @Test
    @DisplayName("UT-DOM-02 工厂按角色还原具体子类，信用分边界被限制在 0-100")
    void factoryRestoresSubclassesAndClampsCredit() {
        User teacher = UserFactory.restore(7L, "t7", "hash", "王芳", "计科", Role.TEACHER, 88);
        assertInstanceOf(Teacher.class, teacher);
        assertEquals(7L, teacher.getId());
        assertEquals(88, teacher.getCreditScore());

        User admin = UserFactory.restore(8L, "a8", "hash", "管理员", "中心", Role.ADMIN, 150);
        assertInstanceOf(Admin.class, admin);
        assertEquals(100, admin.getCreditScore());
        admin.applyCreditDelta(-30);
        assertEquals(70, admin.getCreditScore());
        admin.applyCreditDelta(-100);
        assertEquals(0, admin.getCreditScore());
        assertFalse(admin.canReserveByCredit() && admin.getCreditScore() < admin.minCreditToReserve());
        admin.applyCreditDelta(120);
        assertEquals(100, admin.getCreditScore());
    }

    @Test
    @DisplayName("UT-DOM-03 固定设备与便携设备的多态费率、时长和提示不同")
    void equipmentPolymorphism() {
        Equipment fixed = new FixedEquipment(1L, "F-01", "示波器", "仪器", 1L, EquipmentStatus.AVAILABLE);
        Equipment portable = new PortableEquipment(2L, "P-01", "开发板", "套件", 1L, EquipmentStatus.AVAILABLE);

        assertEquals(EquipmentType.FIXED, fixed.type());
        assertEquals(8, fixed.maxReservationHours());
        assertEquals(2, fixed.overduePenaltyPerHour());
        assertTrue(fixed.usageTip().contains("实验室内"));

        assertEquals(EquipmentType.PORTABLE, portable.type());
        assertEquals(12, portable.maxReservationHours());
        assertEquals(5, portable.overduePenaltyPerHour());
        assertTrue(portable.usageTip().contains("归还"));

        assertTrue(fixed.isAvailable());
        fixed.changeStatus(EquipmentStatus.RETIRED);
        assertFalse(fixed.isAvailable());
        assertEquals(EquipmentStatus.RETIRED, fixed.getStatus());

        Equipment restored = EquipmentFactory.restore(2L, "P-01", "开发板", "套件",
                EquipmentType.PORTABLE, 1L, EquipmentStatus.AVAILABLE);
        assertInstanceOf(PortableEquipment.class, restored);
        restored.fillLabName("嵌入式实验室");
        assertEquals("嵌入式实验室", restored.getLabName());
    }
}
