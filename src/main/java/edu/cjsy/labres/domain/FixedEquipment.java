package edu.cjsy.labres.domain;

/** 固定设备（如示波器、工作站）：须在实验室内使用，单次最长 8 小时，逾期每小时扣 2 分。 */
public class FixedEquipment extends Equipment {

    public static final int MAX_HOURS = 8;
    public static final int PENALTY_PER_HOUR = 2;

    public FixedEquipment(Long id, String assetCode, String name, String category,
                          Long labId, EquipmentStatus status) {
        super(id, assetCode, name, category, labId, status);
    }

    @Override
    public EquipmentType type() {
        return EquipmentType.FIXED;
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
        return "固定设备须在实验室内使用，用毕请及时归还/释放工位";
    }
}
