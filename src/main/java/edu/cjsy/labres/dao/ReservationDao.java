package edu.cjsy.labres.dao;

import edu.cjsy.labres.domain.Reservation;
import edu.cjsy.labres.domain.ReservationStatus;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/** 预约数据访问接口。 */
public interface ReservationDao {

    long insert(Reservation reservation) throws SQLException;

    Optional<Reservation> findById(long id) throws SQLException;

    /** 在当前事务中锁定预约行（SELECT ... FOR UPDATE）。 */
    Optional<Reservation> findByIdForUpdate(long id) throws SQLException;

    List<Reservation> findBlockingByEquipment(long equipmentId) throws SQLException;

    List<Reservation> findByUser(long userId, ReservationStatus status) throws SQLException;

    List<Reservation> findAll() throws SQLException;

    int countActiveByUser(long userId) throws SQLException;

    /** 条件更新状态（CAS）：仅当当前状态等于 expected 时改为 target，返回影响行数。 */
    int updateStatus(long id, ReservationStatus expected, ReservationStatus target) throws SQLException;

    int checkIn(long id, LocalDateTime time) throws SQLException;

    int finish(long id, LocalDateTime time) throws SQLException;

    /** 状态为 RESERVED 且 start_time 早于 threshold 的预约（超过签到宽限期）。 */
    List<Reservation> findNoShowCandidates(LocalDateTime threshold) throws SQLException;

    /** 状态为 IN_USE 且 end_time 早于 now 的预约。 */
    List<Reservation> findOverdueCandidates(LocalDateTime now) throws SQLException;
}
