package edu.cjsy.labres.service.impl;

import edu.cjsy.labres.dao.DaoFactory;
import edu.cjsy.labres.dao.TransactionManager;
import edu.cjsy.labres.domain.CreditLog;
import edu.cjsy.labres.domain.Equipment;
import edu.cjsy.labres.domain.Reservation;
import edu.cjsy.labres.domain.ReservationStatus;
import edu.cjsy.labres.domain.User;
import edu.cjsy.labres.service.ReservationTaskService;
import edu.cjsy.labres.service.dto.TaskSummary;
import edu.cjsy.labres.service.notify.NotificationSender;
import edu.cjsy.labres.service.policy.PenaltyPolicy;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * 定时任务实现：
 * 1) 超过签到宽限期仍为 RESERVED 的预约 → NO_SHOW 并扣信用分；
 * 2) 超过结束时间仍为 IN_USE 的预约 → OVERDUE（归还时再结算逾期扣分）。
 * 每条记录在独立事务中处理并使用条件 UPDATE，重复执行不会重复扣分（幂等）。
 */
public class ReservationTaskServiceImpl implements ReservationTaskService {

    private static final Logger LOG = Logger.getLogger(ReservationTaskServiceImpl.class.getName());

    private final TransactionManager txManager;
    private final PenaltyPolicy penaltyPolicy;
    private final NotificationSender notifier;
    private final Clock clock;
    private final int graceMinutes;

    public ReservationTaskServiceImpl(TransactionManager txManager, PenaltyPolicy penaltyPolicy,
                                      NotificationSender notifier, Clock clock, int graceMinutes) {
        this.txManager = txManager;
        this.penaltyPolicy = penaltyPolicy;
        this.notifier = notifier;
        this.clock = clock;
        this.graceMinutes = graceMinutes;
    }

    @Override
    public TaskSummary processDueTasks() {
        LocalDateTime now = LocalDateTime.now(clock);
        int noShow = processNoShows(now);
        int overdue = markOverdue(now);
        return new TaskSummary(noShow, overdue);
    }

    private int processNoShows(LocalDateTime now) {
        LocalDateTime threshold = now.minusMinutes(graceMinutes);
        List<Long> candidateIds = txManager.execute(conn ->
                new DaoFactory(conn).reservationDao().findNoShowCandidates(threshold).stream()
                        .map(Reservation::getId).toList());
        int processed = 0;
        for (Long id : candidateIds) {
            try {
                NoShowOutcome outcome = txManager.execute(conn -> {
                    DaoFactory dao = new DaoFactory(conn);
                    Reservation reservation = dao.reservationDao().findByIdForUpdate(id).orElse(null);
                    if (reservation == null || reservation.getStatus() != ReservationStatus.RESERVED
                            || !now.isAfter(reservation.getStartTime().plusMinutes(graceMinutes))) {
                        return null;
                    }
                    int rows = dao.reservationDao().updateStatus(
                            id, ReservationStatus.RESERVED, ReservationStatus.NO_SHOW);
                    if (rows != 1) {
                        return null;
                    }
                    Equipment equipment = dao.equipmentDao()
                            .findById(reservation.getEquipmentId()).orElse(null);
                    String equipmentName = equipment == null
                            ? ("#" + reservation.getEquipmentId()) : equipment.getName();
                    User user = dao.userDao().lockById(reservation.getUserId()).orElse(null);
                    int actualDelta = 0;
                    int creditAfter = user == null ? 0 : user.getCreditScore();
                    if (user != null) {
                        int before = user.getCreditScore();
                        creditAfter = user.applyCreditDelta(penaltyPolicy.noShowPenalty());
                        actualDelta = creditAfter - before;
                        if (actualDelta != 0) {
                            dao.userDao().updateCreditScore(user.getId(), creditAfter);
                            dao.creditLogDao().insert(new CreditLog(null, user.getId(), id, actualDelta,
                                    creditAfter, "预约未签到（预约#" + id + "，设备：" + equipmentName + "）", now));
                        }
                    }
                    String recipient = user == null ? "用户#" + reservation.getUserId()
                            : user.getRealName() + "(" + user.getUsername() + ")";
                    return new NoShowOutcome(reservation, equipmentName, actualDelta, creditAfter, recipient);
                });
                if (outcome != null) {
                    processed++;
                    if (outcome.actualDelta() < 0) {
                        notifier.send(outcome.recipient(),
                                "未签到扣分", "预约 #" + id + "（" + outcome.equipmentName() + "）超时未签到，扣减信用分 "
                                        + (-outcome.actualDelta()) + "，当前信用分 " + outcome.creditAfter());
                    }
                }
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "处理未签到预约 #" + id + " 失败", e);
            }
        }
        return processed;
    }

    private int markOverdue(LocalDateTime now) {
        List<Long> candidateIds = txManager.execute(conn ->
                new DaoFactory(conn).reservationDao().findOverdueCandidates(now).stream()
                        .map(Reservation::getId).toList());
        int processed = 0;
        for (Long id : candidateIds) {
            try {
                OverdueOutcome outcome = txManager.execute(conn -> {
                    DaoFactory dao = new DaoFactory(conn);
                    Reservation reservation = dao.reservationDao().findByIdForUpdate(id).orElse(null);
                    if (reservation == null || reservation.getStatus() != ReservationStatus.IN_USE
                            || !now.isAfter(reservation.getEndTime())) {
                        return null;
                    }
                    int rows = dao.reservationDao()
                            .updateStatus(id, ReservationStatus.IN_USE, ReservationStatus.OVERDUE);
                    if (rows != 1) {
                        return null;
                    }
                    Equipment equipment = dao.equipmentDao()
                            .findById(reservation.getEquipmentId()).orElse(null);
                    User user = dao.userDao().findById(reservation.getUserId()).orElse(null);
                    String recipient = user == null ? "用户#" + reservation.getUserId()
                            : user.getRealName() + "(" + user.getUsername() + ")";
                    return new OverdueOutcome(reservation,
                            equipment == null ? ("#" + reservation.getEquipmentId()) : equipment.getName(), recipient);
                });
                if (outcome != null) {
                    processed++;
                    notifier.send(outcome.recipient(),
                            "使用逾期", "预约 #" + id + "（" + outcome.equipmentName()
                                    + "）已超过结束时间，请尽快归还，逾期将按小时扣减信用分");
                }
            } catch (RuntimeException e) {
                LOG.log(Level.WARNING, "处理逾期预约 #" + id + " 失败", e);
            }
        }
        return processed;
    }

    private record NoShowOutcome(Reservation reservation, String equipmentName, int actualDelta,
                                 int creditAfter, String recipient) {
    }

    private record OverdueOutcome(Reservation reservation, String equipmentName, String recipient) {
    }
}
