package edu.cjsy.labres.support;

/** 测试夹具：一套实验室、设备与用户数据。 */
public record TestFixture(long adminId, long teacherId, long studentId, long student2Id,
                          long lowCreditStudentId, long labId, long fixedEquipmentId, long portableEquipmentId,
                          String studentUsername, String student2Username, String adminUsername) {

    public static TestFixture createDefault() {
        long admin = TestDatabase.insertUser("admin_t", "ADMIN", 100);
        long teacher = TestDatabase.insertUser("teacher_t", "TEACHER", 100);
        long student = TestDatabase.insertUser("student_t1", "STUDENT", 100);
        long student2 = TestDatabase.insertUser("student_t2", "STUDENT", 100);
        long lowCredit = TestDatabase.insertUser("student_low", "STUDENT", 55);
        long lab = TestDatabase.insertLab("测试实验室", "实验楼T", "T101", "08:00", "22:00");
        long fixed = TestDatabase.insertEquipment("TEST-FIX-01", "测试示波器", "仪器仪表", "FIXED", lab, "AVAILABLE");
        long portable = TestDatabase.insertEquipment("TEST-PORT-01", "测试开发板", "开发套件", "PORTABLE", lab, "AVAILABLE");
        return new TestFixture(admin, teacher, student, student2, lowCredit, lab, fixed, portable,
                "student_t1", "student_t2", "admin_t");
    }
}
