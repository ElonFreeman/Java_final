package edu.cjsy.labres.domain;

import edu.cjsy.labres.util.TimeUtil;
import java.time.LocalDateTime;

/** 设备维护记录：维护时段内设备不可被预约。 */
public class MaintenanceRecord {

    private final Long id;
    private final Long equipmentId;
    private final Long adminId;
    private final LocalDateTime startTime;
    private final LocalDateTime endTime;
    private final String reason;
    private final LocalDateTime createdAt;
    private String equipmentName;
    private String adminName;

    public MaintenanceRecord(Long id, Long equipmentId, Long adminId, LocalDateTime startTime,
                             LocalDateTime endTime, String reason, LocalDateTime createdAt) {
        this.id = id;
        this.equipmentId = equipmentId;
        this.adminId = adminId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.reason = reason;
        this.createdAt = createdAt;
    }

    public boolean overlaps(LocalDateTime otherStart, LocalDateTime otherEnd) {
        return TimeUtil.overlaps(startTime, endTime, otherStart, otherEnd);
    }

    public void attachDisplayInfo(String equipmentName, String adminName) {
        this.equipmentName = equipmentName;
        this.adminName = adminName;
    }

    public Long getId() {
        return id;
    }

    public Long getEquipmentId() {
        return equipmentId;
    }

    public Long getAdminId() {
        return adminId;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public String getReason() {
        return reason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getEquipmentName() {
        return equipmentName;
    }

    public String getAdminName() {
        return adminName;
    }
}
