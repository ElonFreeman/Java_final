package edu.cjsy.labres.domain;

import edu.cjsy.labres.exception.ConflictException;
import edu.cjsy.labres.exception.ValidationException;
import edu.cjsy.labres.util.TimeUtil;
import java.time.Duration;
import java.time.LocalDateTime;

/**
 * 预约实体，状态迁移与合法性判断封装在实体内部：
 * RESERVED → IN_USE（签到）/ CANCELLED（取消）/ NO_SHOW（超时未签到）；
 * IN_USE → OVERDUE（超时未还）→ COMPLETED（归还）；IN_USE → COMPLETED。
 */
public class Reservation {

    private final Long id;
    private final Long userId;
    private final Long equipmentId;
    private final LocalDateTime startTime;
    private final LocalDateTime endTime;
    private ReservationStatus status;
    private LocalDateTime checkedInAt;
    private LocalDateTime returnedAt;
    private final LocalDateTime createdAt;

    /** 联表展示字段。 */
    private String userName;
    private String equipmentName;
    private String assetCode;

    public Reservation(Long id, Long userId, Long equipmentId, LocalDateTime startTime, LocalDateTime endTime,
                       ReservationStatus status, LocalDateTime checkedInAt, LocalDateTime returnedAt,
                       LocalDateTime createdAt) {
        this.id = id;
        this.userId = userId;
        this.equipmentId = equipmentId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
        this.checkedInAt = checkedInAt;
        this.returnedAt = returnedAt;
        this.createdAt = createdAt;
    }

    /** 新建一个“已预约”状态的预约（尚未持久化，id 为 null）。 */
    public static Reservation create(Long userId, Long equipmentId, LocalDateTime startTime, LocalDateTime endTime,
                                     LocalDateTime createdAt) {
        return new Reservation(null, userId, equipmentId, startTime, endTime,
                ReservationStatus.RESERVED, null, null, createdAt);
    }

    /** 签到：仅 RESERVED 且处于 [开始, 开始+宽限期] 内允许。 */
    public void checkIn(LocalDateTime now, int graceMinutes) {
        if (status != ReservationStatus.RESERVED) {
            throw new ConflictException("当前预约状态为“" + status.label() + "”，不可签到");
        }
        if (now.isBefore(startTime)) {
            throw new ValidationException("未到预约开始时间，不能签到");
        }
        LocalDateTime deadline = startTime.plusMinutes(graceMinutes);
        if (now.isAfter(deadline)) {
            throw new ValidationException("已超过签到宽限期（开始后 " + graceMinutes + " 分钟）");
        }
        this.status = ReservationStatus.IN_USE;
        this.checkedInAt = now;
    }

    /** 取消：仅未开始的 RESERVED 预约可取消。 */
    public void cancel(LocalDateTime now) {
        if (status != ReservationStatus.RESERVED) {
            throw new ConflictException("仅“已预约”状态可取消，当前为“" + status.label() + "”");
        }
        if (!now.isBefore(startTime)) {
            throw new ValidationException("预约已开始，不能取消");
        }
        this.status = ReservationStatus.CANCELLED;
    }

    /** 归还/结束使用：仅 IN_USE 或 OVERDUE 可归还。 */
    public void finish(LocalDateTime now) {
        if (!status.canReturn()) {
            throw new ConflictException("当前预约状态为“" + status.label() + "”，不可归还");
        }
        this.status = ReservationStatus.COMPLETED;
        this.returnedAt = now;
    }

    /** 定时任务标记未签到。 */
    public void markNoShow() {
        if (status != ReservationStatus.RESERVED) {
            throw new ConflictException("仅“已预约”状态可标记未签到，当前为“" + status.label() + "”");
        }
        this.status = ReservationStatus.NO_SHOW;
    }

    /** 定时任务标记逾期（尚未归还）。 */
    public void markOverdue() {
        if (status != ReservationStatus.IN_USE) {
            throw new ConflictException("仅“使用中”状态可标记逾期，当前为“" + status.label() + "”");
        }
        this.status = ReservationStatus.OVERDUE;
    }

    /** 相对结束时间的逾期分钟数；未逾期返回 0。 */
    public long overdueMinutes(LocalDateTime now) {
        if (!now.isAfter(endTime)) {
            return 0;
        }
        return Duration.between(endTime, now).toMinutes();
    }

    public boolean overlaps(LocalDateTime otherStart, LocalDateTime otherEnd) {
        return TimeUtil.overlaps(startTime, endTime, otherStart, otherEnd);
    }

    public boolean isBlocking() {
        return status.blocksSlot();
    }

    public boolean isOwnedBy(Long ownerId) {
        return ownerId != null && ownerId.equals(userId);
    }

    /** 追加联表展示字段。 */
    public void attachDisplayInfo(String userName, String equipmentName, String assetCode) {
        this.userName = userName;
        this.equipmentName = equipmentName;
        this.assetCode = assetCode;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getEquipmentId() {
        return equipmentId;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public LocalDateTime getCheckedInAt() {
        return checkedInAt;
    }

    public LocalDateTime getReturnedAt() {
        return returnedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getUserName() {
        return userName;
    }

    public String getEquipmentName() {
        return equipmentName;
    }

    public String getAssetCode() {
        return assetCode;
    }
}
