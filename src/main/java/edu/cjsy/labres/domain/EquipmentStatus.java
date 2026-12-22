package edu.cjsy.labres.domain;

/** 设备状态。 */
public enum EquipmentStatus {
    AVAILABLE("可用"),
    RETIRED("已停用");

    private final String label;

    EquipmentStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
