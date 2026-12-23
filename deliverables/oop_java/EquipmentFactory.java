package edu.cjsy.labres.domain;

/** 根据设备类型枚举创建固定设备或便携设备子类实例。 */
public final class EquipmentFactory {

    private EquipmentFactory() {
    }

    public static Equipment restore(Long id, String assetCode, String name, String category,
                                    EquipmentType type, Long labId, EquipmentStatus status) {
        return switch (type) {
            case FIXED -> new FixedEquipment(id, assetCode, name, category, labId, status);
            case PORTABLE -> new PortableEquipment(id, assetCode, name, category, labId, status);
        };
    }
}
