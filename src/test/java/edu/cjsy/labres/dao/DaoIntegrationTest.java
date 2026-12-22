package edu.cjsy.labres.dao;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.cjsy.labres.domain.Admin;
import edu.cjsy.labres.domain.CreditLog;
import edu.cjsy.labres.domain.Equipment;
import edu.cjsy.labres.domain.EquipmentFactory;
import edu.cjsy.labres.domain.EquipmentStatus;
import edu.cjsy.labres.domain.EquipmentType;
import edu.cjsy.labres.domain.FixedEquipment;
import edu.cjsy.labres.domain.Lab;
import edu.cjsy.labres.domain.MaintenanceRecord;
import edu.cjsy.labres.domain.PortableEquipment;
import edu.cjsy.labres.domain.Reservation;
import edu.cjsy.labres.domain.ReservationStatus;
import edu.cjsy.labres.domain.Student;
import edu.cjsy.labres.domain.User;
import edu.cjsy.labres.exception.DataAccessException;
import edu.cjsy.labres.support.TestDatabase;
import edu.cjsy.labres.support.TestFixture;
import edu.cjsy.labres.util.PasswordUtil;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("DAO 层 JDBC 集成测试")
class DaoIntegrationTest {

    private final TransactionManager tx = new TransactionManager();
    private TestFixture fx;

    @BeforeEach
    void setUp() {
        TestDatabase.resetSchema();
        fx = TestFixture.createDefault();
    }

    private LocalDateTime tomorrow(int hour, int minute) {
        return LocalDateTime.now().toLocalDate().plusDays(1).atTime(hour, minute);
    }

    @Test
    @DisplayName("IT-DAO-01 UserDao：按用户名/主键查询、工厂多态还原、新增、修改信用分与行锁查询")
    void userDaoCrud() {
        tx.execute(conn -> {
            UserDao dao = new DaoFactory(conn).userDao();
            User student = dao.findByUsername("student_t1").orElseThrow();
            assertInstanceOf(Student.class, student);
            assertEquals(100, student.getCreditScore());

            User admin = dao.findById(fx.adminId()).orElseThrow();
            assertInstanceOf(Admin.class, admin);
            assertEquals("ADMIN", admin.role().name());

            User created = new Student(null, "new_student", "unused", "新同学", "计科", 100);
            long newId = dao.insert(created, PasswordUtil.hash("abc123"));
            assertTrue(newId > 0);
            assertTrue(dao.findByUsername("new_student").isPresent());

            dao.updateCreditScore(newId, 88);
            assertEquals(88, dao.findById(newId).orElseThrow().getCreditScore());
            assertEquals(88, dao.lockById(newId).orElseThrow().getCreditScore());

            assertEquals(6, dao.findAll().size());
            assertTrue(dao.findByUsername("no_such_user").isEmpty());
            assertTrue(dao.findById(99999L).isEmpty());
            assertTrue(dao.lockById(99999L).isEmpty());
            return null;
        });
    }

    @Test
    @DisplayName("IT-DAO-02 LabDao 与 EquipmentDao：联表带出实验室名称、多态还原、条件查询与更新")
    void labAndEquipmentDao() {
        tx.execute(conn -> {
            DaoFactory dao = new DaoFactory(conn);
            LabDao labDao = dao.labDao();
            assertEquals(1, labDao.findAll().size());
            Lab lab = labDao.findById(fx.labId()).orElseThrow();
            assertEquals("测试实验室", lab.getName());
            assertEquals(LocalTime.of(8, 0), lab.getOpenTime());

            long newLabId = labDao.insert(new Lab(null, "新实验室", "实验楼B", "B201",
                    LocalTime.of(9, 0), LocalTime.of(18, 0)));
            assertEquals(2, labDao.findAll().size());
            assertEquals("B201", labDao.findById(newLabId).orElseThrow().getRoomNo());

            EquipmentDao equipmentDao = dao.equipmentDao();
            Equipment fixed = equipmentDao.findById(fx.fixedEquipmentId()).orElseThrow();
            assertInstanceOf(FixedEquipment.class, fixed);
            assertEquals("测试实验室", fixed.getLabName());
            assertEquals("TEST-FIX-01", fixed.getAssetCode());

            Equipment locked = equipmentDao.lockById(fx.portableEquipmentId()).orElseThrow();
            assertInstanceOf(PortableEquipment.class, locked);
            assertEquals(EquipmentType.PORTABLE, locked.type());

            Equipment created = EquipmentFactory.restore(null, "NEW-FIX-01", "新示波器", "仪器",
                    EquipmentType.FIXED, newLabId, EquipmentStatus.AVAILABLE);
            long newEqId = equipmentDao.insert(created);
            assertTrue(newEqId > 0);
            assertEquals("新实验室", equipmentDao.findById(newEqId).orElseThrow().getLabName());

            assertEquals(3, equipmentDao.search(null, null, null).size());
            assertEquals(2, equipmentDao.search(fx.labId(), null, null).size());
            assertEquals(1, equipmentDao.search(null, EquipmentType.PORTABLE, null).size());
            assertEquals(0, equipmentDao.search(null, null, EquipmentStatus.RETIRED).size());

            Equipment retireTarget = EquipmentFactory.restore(newEqId, "NEW-FIX-01", "改名示波器", "仪器",
                    EquipmentType.FIXED, fx.labId(), EquipmentStatus.RETIRED);
            equipmentDao.update(retireTarget);
            Equipment updated = equipmentDao.findById(newEqId).orElseThrow();
            assertEquals("改名示波器", updated.getName());
            assertEquals(fx.labId(), updated.getLabId());
            assertEquals(EquipmentStatus.RETIRED, updated.getStatus());
            assertEquals(1, equipmentDao.search(null, null, EquipmentStatus.RETIRED).size());

            equipmentDao.updateStatus(fx.portableEquipmentId(), EquipmentStatus.RETIRED);
            assertEquals(EquipmentStatus.RETIRED,
                    equipmentDao.findByAssetCode("TEST-PORT-01").orElseThrow().getStatus());
            assertTrue(equipmentDao.findByAssetCode("NOPE").isEmpty());
            return null;
        });
    }

    @Test
    @DisplayName("IT-DAO-03 ReservationDao：插入、联表查询、条件更新（CAS）与签到/归还")
    void reservationDaoCrudAndCas() {
        tx.execute(conn -> {
            DaoFactory dao = new DaoFactory(conn);
            ReservationDao reservationDao = dao.reservationDao();

            LocalDateTime start = tomorrow(10, 0);
            LocalDateTime end = tomorrow(12, 0);
            Reservation created = Reservation.create(fx.studentId(), fx.fixedEquipmentId(), start, end,
                    LocalDateTime.now());
            long id = reservationDao.insert(created);
            assertTrue(id > 0);

            Reservation loaded = reservationDao.findById(id).orElseThrow();
            assertEquals(ReservationStatus.RESERVED, loaded.getStatus());
            assertEquals("测试student_t1", loaded.getUserName());
            assertEquals("测试示波器", loaded.getEquipmentName());
            assertEquals("TEST-FIX-01", loaded.getAssetCode());
            assertNull(loaded.getCheckedInAt());

            Reservation locked = reservationDao.findByIdForUpdate(id).orElseThrow();
            assertEquals(id, locked.getId());

            assertEquals(1, reservationDao.countActiveByUser(fx.studentId()));
            assertEquals(1, reservationDao.findBlockingByEquipment(fx.fixedEquipmentId()).size());
            assertEquals(1, reservationDao.findByUser(fx.studentId(), null).size());
            assertEquals(1, reservationDao.findByUser(fx.studentId(), ReservationStatus.RESERVED).size());
            assertEquals(0, reservationDao.findByUser(fx.studentId(), ReservationStatus.CANCELLED).size());
            assertEquals(1, reservationDao.findAll().size());

            assertEquals(0, reservationDao.finish(id, end));

            assertEquals(1, reservationDao.updateStatus(id, ReservationStatus.RESERVED, ReservationStatus.CANCELLED));
            assertEquals(0, reservationDao.updateStatus(id, ReservationStatus.RESERVED, ReservationStatus.CANCELLED));
            assertEquals(ReservationStatus.CANCELLED, reservationDao.findById(id).orElseThrow().getStatus());
            assertEquals(0, reservationDao.countActiveByUser(fx.studentId()));

            long secondId = reservationDao.insert(Reservation.create(fx.student2Id(), fx.portableEquipmentId(),
                    start, end, LocalDateTime.now()));
            assertEquals(1, reservationDao.checkIn(secondId, start.plusMinutes(2)));
            assertEquals(0, reservationDao.checkIn(secondId, start.plusMinutes(3)));
            Reservation inUse = reservationDao.findById(secondId).orElseThrow();
            assertEquals(ReservationStatus.IN_USE, inUse.getStatus());
            assertNotNull(inUse.getCheckedInAt());

            assertEquals(1, reservationDao.finish(secondId, end.plusMinutes(10)));
            assertEquals(0, reservationDao.finish(secondId, end.plusMinutes(20)));
            Reservation finished = reservationDao.findById(secondId).orElseThrow();
            assertEquals(ReservationStatus.COMPLETED, finished.getStatus());
            assertNotNull(finished.getReturnedAt());
            return null;
        });
    }

    @Test
    @DisplayName("IT-DAO-04 ReservationDao：有效预约过滤与定时任务候选查询")
    void reservationDaoFiltersAndCandidates() {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime day = now.toLocalDate().plusDays(1).atStartOfDay();
        // 已取消与未签到不应占用时段
        long cancelled = TestDatabase.insertReservation(fx.studentId(), fx.fixedEquipmentId(),
                day.withHour(10), day.withHour(11), "CANCELLED", null, null);
        TestDatabase.insertReservation(fx.studentId(), fx.fixedEquipmentId(),
                day.withHour(11), day.withHour(12), "NO_SHOW", null, null);
        // 超过签到宽限期的 RESERVED 与超过结束时间的 IN_USE
        long noShowId = TestDatabase.insertReservation(fx.studentId(), fx.fixedEquipmentId(),
                now.minusMinutes(40), now.minusMinutes(10), "RESERVED", null, null);
        long overdueId = TestDatabase.insertReservation(fx.student2Id(), fx.portableEquipmentId(),
                now.minusHours(3), now.minusHours(1), "IN_USE", now.minusHours(3), null);
        TestDatabase.insertReservation(fx.student2Id(), fx.fixedEquipmentId(),
                now.plusHours(2), now.plusHours(3), "RESERVED", null, null);

        tx.execute(conn -> {
            ReservationDao reservationDao = new DaoFactory(conn).reservationDao();
            assertEquals(0, reservationDao.findBlockingByEquipment(fx.fixedEquipmentId()).stream()
                    .filter(r -> r.getStatus() == ReservationStatus.CANCELLED || r.getStatus() == ReservationStatus.NO_SHOW)
                    .count());
            assertEquals(1, reservationDao.countActiveByUser(fx.studentId()));
            assertEquals(1, reservationDao.findByUser(fx.studentId(), ReservationStatus.CANCELLED).size());
            assertTrue(reservationDao.findById(cancelled).isPresent());

            List<Reservation> noShowCandidates = reservationDao.findNoShowCandidates(now.minusMinutes(15));
            assertEquals(1, noShowCandidates.size());
            assertEquals(noShowId, noShowCandidates.get(0).getId());

            List<Reservation> overdueCandidates = reservationDao.findOverdueCandidates(now);
            assertEquals(1, overdueCandidates.size());
            assertEquals(overdueId, overdueCandidates.get(0).getId());
            return null;
        });
    }

    @Test
    @DisplayName("IT-DAO-05 MaintenanceDao 与 CreditLogDao：联表字段、可空外键与流水倒序")
    void maintenanceAndCreditLogDao() {
        tx.execute(conn -> {
            DaoFactory dao = new DaoFactory(conn);
            LocalDateTime start = tomorrow(14, 0);
            LocalDateTime end = tomorrow(16, 0);
            MaintenanceRecord record = new MaintenanceRecord(null, fx.fixedEquipmentId(), fx.adminId(),
                    start, end, "固件升级", LocalDateTime.now());
            long maintenanceId = dao.maintenanceDao().insert(record);
            MaintenanceRecord loaded = dao.maintenanceDao().findById(maintenanceId).orElseThrow();
            assertEquals("测试示波器", loaded.getEquipmentName());
            assertEquals("测试admin_t", loaded.getAdminName());
            assertEquals("固件升级", loaded.getReason());
            assertEquals(1, dao.maintenanceDao().findByEquipment(fx.fixedEquipmentId()).size());
            assertEquals(1, dao.maintenanceDao().findAll().size());

            CreditLogDao creditLogDao = dao.creditLogDao();
            long reservationId = dao.reservationDao().insert(Reservation.create(fx.studentId(),
                    fx.fixedEquipmentId(), tomorrow(10, 0), tomorrow(11, 0), LocalDateTime.now()));
            creditLogDao.insert(new CreditLog(null, fx.studentId(), null, -10, 90, "管理员调整：测试", LocalDateTime.now()));
            creditLogDao.insert(new CreditLog(null, fx.studentId(), reservationId, -5, 85, "逾期归还", LocalDateTime.now()));

            List<CreditLog> logs = creditLogDao.findByUser(fx.studentId());
            assertEquals(2, logs.size());
            CreditLog latest = logs.get(0);
            assertEquals(-5, latest.getDelta());
            assertEquals(85, latest.getBalanceAfter());
            assertEquals(reservationId, latest.getReservationId());
            assertEquals("测试student_t1", latest.getUserName());
            CreditLog older = logs.get(1);
            assertNull(older.getReservationId(), "reservation_id 为 NULL 时应还原为 null");
            assertEquals(90, older.getBalanceAfter());
            return null;
        });
    }

    @Test
    @DisplayName("IT-DAO-06 数据库约束与事务回滚：唯一键、外键、CHECK 约束及 RuntimeException 回滚")
    void constraintsAndRollback() {
        // 唯一用户名冲突（通过 DAO 插入触发数据库唯一约束）
        assertThrows(DataAccessException.class, () -> tx.execute(conn -> {
            new DaoFactory(conn).userDao().insert(new Student(null, "student_t1", "unused", "重复用户", "计科", 100),
                    PasswordUtil.hash("123456"));
            return null;
        }));

        // 外键约束：实验室不存在
        assertThrows(DataAccessException.class, () -> tx.execute(conn -> {
            new DaoFactory(conn).equipmentDao().insert(EquipmentFactory.restore(null, "BAD-FK-01", "坏设备",
                    "仪器", EquipmentType.FIXED, 99999L, EquipmentStatus.AVAILABLE));
            return null;
        }));

        // CHECK 约束：结束时间必须晚于开始时间
        LocalDateTime start = tomorrow(10, 0);
        assertThrows(DataAccessException.class, () -> tx.execute(conn -> {
            new DaoFactory(conn).reservationDao().insert(Reservation.create(fx.studentId(),
                    fx.fixedEquipmentId(), start, start, LocalDateTime.now()));
            return null;
        }));

        // 事务回滚：先插入再抛运行时异常，插入应被撤销
        assertThrows(IllegalStateException.class, () -> tx.execute(conn -> {
            new DaoFactory(conn).reservationDao().insert(Reservation.create(fx.studentId(),
                    fx.fixedEquipmentId(), start, start.plusHours(1), LocalDateTime.now()));
            throw new IllegalStateException("模拟业务异常触发回滚");
        }));
        assertEquals(0, TestDatabase.count("SELECT COUNT(*) FROM reservation"));

        // 正常提交
        tx.execute(conn -> {
            new DaoFactory(conn).reservationDao().insert(Reservation.create(fx.studentId(),
                    fx.fixedEquipmentId(), start, start.plusHours(1), LocalDateTime.now()));
            return null;
        });
        assertEquals(1, TestDatabase.count("SELECT COUNT(*) FROM reservation"));
        assertFalse(TestDatabase.count("SELECT COUNT(*) FROM reservation WHERE status <> 'RESERVED'") > 0);
    }
}
