package edu.cjsy.labres.domain;

/** 设备类型：固定设备与便携设备在 Java 中对应不同子类。 */
public enum EquipmentType {
    FIXED("固定设备"),
    PORTABLE("便携设备");

    private final String label;

    EquipmentType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}
