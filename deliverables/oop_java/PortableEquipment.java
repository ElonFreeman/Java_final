package edu.cjsy.labres.domain;

/** 便携设备（如开发板、投影仪）：可带出实验室，单次最长 12 小时，逾期每小时扣 5 分。 */
public class PortableEquipment extends Equipment {

    public static final int MAX_HOURS = 12;
    public static final int PENALTY_PER_HOUR = 5;

    public PortableEquipment(Long id, String assetCode, String name, String category,
                             Long labId, EquipmentStatus status) {
        super(id, assetCode, name, category, labId, status);
    }

    @Override
    public EquipmentType type() {
        return EquipmentType.PORTABLE;
    }

    @Override
    public int maxReservationHours() {
        return MAX_HOURS;
    }

    @Override
    public int overduePenaltyPerHour() {
        return PENALTY_PER_HOUR;
    }

    @Override
    public String usageTip() {
        return "便携设备可带出实验室，请妥善保管并按期归还";
    }
}
