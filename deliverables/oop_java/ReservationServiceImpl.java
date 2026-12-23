package edu.cjsy.labres.service.impl;

import edu.cjsy.labres.dao.DaoFactory;
import edu.cjsy.labres.dao.TransactionManager;
import edu.cjsy.labres.domain.CreditLog;
import edu.cjsy.labres.domain.Equipment;
import edu.cjsy.labres.domain.Lab;
import edu.cjsy.labres.domain.MaintenanceRecord;
import edu.cjsy.labres.domain.Reservation;
import edu.cjsy.labres.domain.ReservationStatus;
import edu.cjsy.labres.domain.User;
import edu.cjsy.labres.exception.ConflictException;
import edu.cjsy.labres.exception.NotFoundException;
import edu.cjsy.labres.exception.PermissionException;
import edu.cjsy.labres.service.ReservationService;
import edu.cjsy.labres.service.dto.ReturnResult;
import edu.cjsy.labres.service.notify.NotificationSender;
import edu.cjsy.labres.service.policy.PenaltyPolicy;
import edu.cjsy.labres.service.policy.ReservationContext;
import edu.cjsy.labres.service.policy.ReservationPolicy;
import edu.cjsy.labres.service.support.EquipmentLockManager;
import edu.cjsy.labres.util.TimeUtil;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 预约业务实现。
 * 并发控制：预约/取消等写操作先获取“设备级可重入锁”让同一设备的请求在 JVM 内串行，
 * 再在数据库事务内通过 SELECT ... FOR UPDATE 锁定设备行/预约行，双重保证不超约、不重复扣分。
 */
public class ReservationServiceImpl implements ReservationService {

    private final TransactionManager txManager;
    private final ReservationPolicy reservationPolicy;
    private final PenaltyPolicy penaltyPolicy;
    private final EquipmentLockManager lockManager;
    private final NotificationSender notifier;
    private final Clock clock;
    private final int graceMinutes;

    public ReservationServiceImpl(TransactionManager txManager,
                                  ReservationPolicy reservationPolicy,
                                  PenaltyPolicy penaltyPolicy,
                                  EquipmentLockManager lockManager,
                                  NotificationSender notifier,
                                  Clock clock,
                                  int graceMinutes) {
        this.txManager = txManager;
        this.reservationPolicy = reservationPolicy;
        this.penaltyPolicy = penaltyPolicy;
        this.lockManager = lockManager;
        this.notifier = notifier;
        this.clock = clock;
        this.graceMinutes = graceMinutes;
    }

    @Override
    public Reservation reserve(long userId, long equipmentId, LocalDateTime start, LocalDateTime end) {
        ReentrantLock lock = lockManager.lockFor(equipmentId);
        lock.lock();
        try {
            LocalDateTime now = LocalDateTime.now(clock);
            ReserveOutcome outcome = txManager.execute(conn -> {
                DaoFactory dao = new DaoFactory(conn);
                // 锁定用户行：同一用户的并发预约（即使设备不同）在事务内串行，
                // 避免“有效预约数上限”在并发下被突破（见缺陷 D02）
                User user = dao.userDao().lockById(userId)
                        .orElseThrow(() -> new NotFoundException("用户不存在：" + userId));
                // 锁设备行：同一设备的并发预约在此串行，保证冲突检查 + 插入的原子性
                dao.equipmentDao().lockById(equipmentId)
                        .orElseThrow(() -> new NotFoundException("设备不存在：" + equipmentId));
                Equipment equipment = dao.equipmentDao().findById(equipmentId)
                        .orElseThrow(() -> new NotFoundException("设备不存在：" + equipmentId));
                Lab lab = dao.labDao().findById(equipment.getLabId())
                        .orElseThrow(() -> new NotFoundException("实验室不存在：" + equipment.getLabId()));

                List<Reservation> existing = dao.reservationDao().findBlockingByEquipment(equipmentId);
                List<MaintenanceRecord> maintenances = dao.maintenanceDao().findByEquipment(equipmentId);
                int activeCount = dao.reservationDao().countActiveByUser(userId);

                reservationPolicy.validate(new ReservationContext(
                        user, equipment, lab, start, end, now, existing, maintenances, activeCount));

                Reservation toCreate = Reservation.create(userId, equipmentId, start, end, now);
                long id = dao.reservationDao().insert(toCreate);
                Reservation saved = dao.reservationDao().findById(id)
                        .orElseThrow(() -> new NotFoundException("预约创建后未找到：" + id));
                return new ReserveOutcome(saved, recipient(user));
            });
            Reservation saved = outcome.reservation();
            notifier.send(outcome.recipient(), "预约成功",
                    "设备“" + saved.getEquipmentName() + "”，时段 " + TimeUtil.format(saved.getStartTime())
                            + " ~ " + TimeUtil.format(saved.getEndTime()) + "，预约号 #" + saved.getId());
            return saved;
        } finally {
            lock.unlock();
        }
    }

    @Override
    public Reservation cancel(long userId, long reservationId) {
        LocalDateTime now = LocalDateTime.now(clock);
        Reservation updated = txManager.execute(conn -> {
            DaoFactory dao = new DaoFactory(conn);
            Reservation reservation = dao.reservationDao().findByIdForUpdate(reservationId)
                    .orElseThrow(() -> new NotFoundException("预约不存在：" + reservationId));
            requireOwner(reservation, userId, "取消");
            reservation.cancel(now);
            int rows = dao.reservationDao().updateStatus(
                    reservationId, ReservationStatus.RESERVED, ReservationStatus.CANCELLED);
            if (rows != 1) {
                throw new ConflictException("预约状态已变化，请刷新后重试");
            }
            return dao.reservationDao().findById(reservationId)
                    .orElseThrow(() -> new NotFoundException("预约不存在：" + reservationId));
        });
        notifier.send(recipientOf(updated), "取消预约", "预约号 #" + reservationId + " 已取消，时段已释放");
        return updated;
    }

    @Override
    public Reservation checkIn(long userId, long reservationId) {
        LocalDateTime now = LocalDateTime.now(clock);
        return txManager.execute(conn -> {
            DaoFactory dao = new DaoFactory(conn);
            Reservation reservation = dao.reservationDao().findByIdForUpdate(reservationId)
                    .orElseThrow(() -> new NotFoundException("预约不存在：" + reservationId));
            requireOwner(reservation, userId, "签到");
            reservation.checkIn(now, graceMinutes);
            int rows = dao.reservationDao().checkIn(reservationId, now);
            if (rows != 1) {
                throw new ConflictException("预约状态已变化，请刷新后重试");
            }
            return dao.reservationDao().findById(reservationId)
                    .orElseThrow(() -> new NotFoundException("预约不存在：" + reservationId));
        });
    }

    @Override
    public ReturnResult finish(long userId, long reservationId) {
        LocalDateTime now = LocalDateTime.now(clock);
        ReturnResult result = txManager.execute(conn -> {
            DaoFactory dao = new DaoFactory(conn);
            Reservation reservation = dao.reservationDao().findByIdForUpdate(reservationId)
                    .orElseThrow(() -> new NotFoundException("预约不存在：" + reservationId));
            requireOwner(reservation, userId, "归还");
            Equipment equipment = dao.equipmentDao().findById(reservation.getEquipmentId())
                    .orElseThrow(() -> new NotFoundException("设备不存在：" + reservation.getEquipmentId()));
            // 锁定用户行，避免同一用户并发归还/扣分时信用分更新丢失
            User user = dao.userDao().lockById(reservation.getUserId())
                    .orElseThrow(() -> new NotFoundException("用户不存在：" + reservation.getUserId()));

            long overdueMinutes = reservation.overdueMinutes(now);
            int penalty = penaltyPolicy.overduePenalty(equipment, overdueMinutes);
            reservation.finish(now);
            int rows = dao.reservationDao().finish(reservationId, now);
            if (rows != 1) {
                throw new ConflictException("预约状态已变化，请刷新后重试");
            }

            int before = user.getCreditScore();
            int creditAfter = before;
            int actualPenalty = 0;
            if (penalty < 0) {
                creditAfter = user.applyCreditDelta(penalty);
                actualPenalty = creditAfter - before;
                if (actualPenalty != 0) {
                    dao.userDao().updateCreditScore(user.getId(), creditAfter);
                    String reason = "逾期归还 " + overdueMinutes + " 分钟（预约#" + reservationId + "）";
                    dao.creditLogDao().insert(new CreditLog(null, user.getId(), reservationId,
                            actualPenalty, creditAfter, reason, now));
                }
            }
            Reservation saved = dao.reservationDao().findById(reservationId)
                    .orElseThrow(() -> new NotFoundException("预约不存在：" + reservationId));
            return new ReturnResult(saved, overdueMinutes, actualPenalty, creditAfter);
        });
        if (result.penalty() < 0) {
            notifier.send(recipientOf(result.reservation()), "逾期归还",
                    "逾期 " + result.overdueMinutes() + " 分钟，扣减信用分 " + (-result.penalty())
                            + "，当前信用分 " + result.creditAfter());
        }
        return result;
    }

    @Override
    public List<Reservation> listMine(long userId) {
        return txManager.execute(conn -> new DaoFactory(conn).reservationDao().findByUser(userId, null));
    }

    @Override
    public List<Reservation> listAll() {
        return txManager.execute(conn -> new DaoFactory(conn).reservationDao().findAll());
    }

    private void requireOwner(Reservation reservation, long userId, String action) {
        if (!reservation.isOwnedBy(userId)) {
            throw new PermissionException("只能" + action + "自己的预约");
        }
    }

    private String recipient(User user) {
        return user.getRealName() + "(" + user.getUsername() + ")";
    }

    private String recipientOf(Reservation reservation) {
        return (reservation.getUserName() == null ? "用户#" + reservation.getUserId() : reservation.getUserName())
                + "(#" + reservation.getUserId() + ")";
    }

    private record ReserveOutcome(Reservation reservation, String recipient) {
    }
}
