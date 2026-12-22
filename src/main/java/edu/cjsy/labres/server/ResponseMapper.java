package edu.cjsy.labres.server;

import edu.cjsy.labres.domain.CreditLog;
import edu.cjsy.labres.domain.Equipment;
import edu.cjsy.labres.domain.Lab;
import edu.cjsy.labres.domain.MaintenanceRecord;
import edu.cjsy.labres.domain.Reservation;
import edu.cjsy.labres.domain.User;
import edu.cjsy.labres.service.dto.ReturnResult;
import edu.cjsy.labres.util.TimeUtil;
import java.util.LinkedHashMap;
import java.util.Map;

/** 领域对象 → 协议展示 Map 的转换器，避免把内部实体结构直接暴露给客户端。 */
public final class ResponseMapper {

    private ResponseMapper() {
    }

    public static Map<String, Object> userMap(User user) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", user.getId());
        map.put("username", user.getUsername());
        map.put("realName", user.getRealName());
        map.put("department", user.getDepartment());
        map.put("role", user.role().name());
        map.put("roleLabel", user.role().label());
        map.put("creditScore", user.getCreditScore());
        map.put("maxReservationHours", user.maxReservationHours());
        map.put("maxActiveReservations", user.maxActiveReservations());
        map.put("maxAdvanceDays", user.maxAdvanceDays());
        map.put("minCreditToReserve", user.minCreditToReserve());
        return map;
    }

    public static Map<String, Object> labMap(Lab lab) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", lab.getId());
        map.put("name", lab.getName());
        map.put("building", lab.getBuilding());
        map.put("roomNo", lab.getRoomNo());
        map.put("location", lab.getLocation());
        map.put("openTime", lab.getOpenTime().toString());
        map.put("closeTime", lab.getCloseTime().toString());
        return map;
    }

    public static Map<String, Object> equipmentMap(Equipment equipment) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", equipment.getId());
        map.put("assetCode", equipment.getAssetCode());
        map.put("name", equipment.getName());
        map.put("category", equipment.getCategory());
        map.put("type", equipment.type().name());
        map.put("typeLabel", equipment.type().label());
        map.put("labId", equipment.getLabId());
        map.put("labName", equipment.getLabName());
        map.put("status", equipment.getStatus().name());
        map.put("statusLabel", equipment.getStatus().label());
        map.put("maxReservationHours", equipment.maxReservationHours());
        map.put("overduePenaltyPerHour", equipment.overduePenaltyPerHour());
        map.put("usageTip", equipment.usageTip());
        return map;
    }

    public static Map<String, Object> reservationMap(Reservation r) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", r.getId());
        map.put("userId", r.getUserId());
        map.put("userName", r.getUserName());
        map.put("equipmentId", r.getEquipmentId());
        map.put("equipmentName", r.getEquipmentName());
        map.put("assetCode", r.getAssetCode());
        map.put("start", TimeUtil.format(r.getStartTime()));
        map.put("end", TimeUtil.format(r.getEndTime()));
        map.put("status", r.getStatus().name());
        map.put("statusLabel", r.getStatus().label());
        map.put("checkedInAt", r.getCheckedInAt() == null ? null : TimeUtil.format(r.getCheckedInAt()));
        map.put("returnedAt", r.getReturnedAt() == null ? null : TimeUtil.format(r.getReturnedAt()));
        map.put("createdAt", r.getCreatedAt() == null ? null : TimeUtil.format(r.getCreatedAt()));
        return map;
    }

    public static Map<String, Object> maintenanceMap(MaintenanceRecord m) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", m.getId());
        map.put("equipmentId", m.getEquipmentId());
        map.put("equipmentName", m.getEquipmentName());
        map.put("adminId", m.getAdminId());
        map.put("adminName", m.getAdminName());
        map.put("start", TimeUtil.format(m.getStartTime()));
        map.put("end", TimeUtil.format(m.getEndTime()));
        map.put("reason", m.getReason());
        return map;
    }

    public static Map<String, Object> creditLogMap(CreditLog log) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("id", log.getId());
        map.put("userId", log.getUserId());
        map.put("userName", log.getUserName());
        map.put("reservationId", log.getReservationId());
        map.put("delta", log.getDelta());
        map.put("balanceAfter", log.getBalanceAfter());
        map.put("reason", log.getReason());
        map.put("createdAt", TimeUtil.format(log.getCreatedAt()));
        return map;
    }

    public static Map<String, Object> returnResultMap(ReturnResult result) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("reservation", reservationMap(result.reservation()));
        map.put("overdueMinutes", result.overdueMinutes());
        map.put("penalty", result.penalty());
        map.put("creditAfter", result.creditAfter());
        return map;
    }
}
