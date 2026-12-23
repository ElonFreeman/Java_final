package edu.cjsy.labres.domain;

/** 预约状态及允许的状态迁移判断。 */
public enum ReservationStatus {
    RESERVED("已预约"),
    IN_USE("使用中"),
    OVERDUE("已逾期"),
    COMPLETED("已完成"),
    CANCELLED("已取消"),
    NO_SHOW("未签到");

    private final String label;

    ReservationStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** 是否占用设备时段（用于冲突检测与有效预约计数）。 */
    public boolean blocksSlot() {
        return this == RESERVED || this == IN_USE || this == OVERDUE;
    }

    public boolean canCheckIn() {
        return this == RESERVED;
    }

    public boolean canReturn() {
        return this == IN_USE || this == OVERDUE;
    }
}
