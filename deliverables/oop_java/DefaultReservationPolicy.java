package edu.cjsy.labres.service.policy;

import edu.cjsy.labres.domain.Equipment;
import edu.cjsy.labres.domain.MaintenanceRecord;
import edu.cjsy.labres.domain.Reservation;
import edu.cjsy.labres.domain.User;
import edu.cjsy.labres.exception.ConflictException;
import edu.cjsy.labres.exception.ValidationException;
import edu.cjsy.labres.util.TimeUtil;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 默认预约规则实现：依次校验设备状态、时间格式与开放时段、时长配额、
 * 信用分、有效预约数量、维护时段与已有预约冲突。
 */
public class DefaultReservationPolicy implements ReservationPolicy {

    public static final int SLOT_MINUTES = 30;

    @Override
    public void validate(ReservationContext ctx) {
        User user = ctx.user();
        Equipment equipment = ctx.equipment();
        LocalDateTime start = ctx.start();
        LocalDateTime end = ctx.end();
        LocalDateTime now = ctx.now();

        if (!equipment.isAvailable()) {
            throw new ConflictException("设备“" + equipment.getName() + "”已停用，无法预约");
        }
        if (start == null || end == null) {
            throw new ValidationException("预约开始时间和结束时间不能为空");
        }
        if (!end.isAfter(start)) {
            throw new ValidationException("结束时间必须晚于开始时间");
        }
        if (!TimeUtil.isHalfHourAligned(start) || !TimeUtil.isHalfHourAligned(end)) {
            throw new ValidationException("预约时间必须以 " + SLOT_MINUTES + " 分钟为单位（整点或半点）");
        }
        if (start.isBefore(now)) {
            throw new ValidationException("不能预约过去的时间");
        }
        if (!start.toLocalDate().equals(end.toLocalDate())) {
            throw new ValidationException("预约必须在同一天内完成（跨天预约暂不支持）");
        }
        LocalDate date = start.toLocalDate();
        if (start.isBefore(ctx.lab().openAt(date)) || end.isAfter(ctx.lab().closeAt(date))) {
            throw new ValidationException("预约时间必须在实验室开放时段 " + ctx.lab().getOpenTime()
                    + "–" + ctx.lab().getCloseTime() + " 内");
        }
        if (start.isAfter(now.plusDays(user.maxAdvanceDays()))) {
            throw new ValidationException("最多只能提前 " + user.maxAdvanceDays() + " 天预约");
        }

        long minutes = Duration.between(start, end).toMinutes();
        int maxHours = Math.min(user.maxReservationHours(), equipment.maxReservationHours());
        if (minutes > maxHours * 60L) {
            throw new ValidationException("单次预约时长不能超过 " + maxHours + " 小时");
        }

        if (user.getCreditScore() < user.minCreditToReserve()) {
            throw new ValidationException("信用分 " + user.getCreditScore() + " 低于预约门槛 "
                    + user.minCreditToReserve() + "，暂不能预约（当前角色：" + user.role().label() + "）");
        }
        if (ctx.activeReservations() >= user.maxActiveReservations()) {
            throw new ConflictException("有效预约数已达上限（" + user.maxActiveReservations() + " 个），请先取消或归还");
        }

        for (MaintenanceRecord record : ctx.maintenances()) {
            if (record.overlaps(start, end)) {
                throw new ConflictException("该时段设备处于维护期（" + record.getReason() + "），无法预约");
            }
        }
        for (Reservation existing : ctx.existingReservations()) {
            if (existing.isBlocking() && existing.overlaps(start, end)) {
                throw new ConflictException("该时段已被预约，请选择其他时段");
            }
        }
    }
}
