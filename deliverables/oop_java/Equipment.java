package edu.cjsy.labres.domain;

/**
 * 设备抽象基类。不同类型设备共用编号、名称、所属实验室、状态等属性，
 * 通过抽象方法体现最长可约时长、逾期计费标准和用法提示的差异（多态）。
 */
public abstract class Equipment {

    private final Long id;
    private final String assetCode;
    private final String name;
    private final String category;
    private final Long labId;
    private EquipmentStatus status;
    /** 由 DAO 联表查询填充的展示字段，不参与业务判断。 */
    private String labName;

    protected Equipment(Long id, String assetCode, String name, String category,
                        Long labId, EquipmentStatus status) {
        this.id = id;
        this.assetCode = assetCode;
        this.name = name;
        this.category = category;
        this.labId = labId;
        this.status = status == null ? EquipmentStatus.AVAILABLE : status;
    }

    public abstract EquipmentType type();

    /** 该类型设备单次预约的最长小时数。 */
    public abstract int maxReservationHours();

    /** 逾期归还时每满 1 小时扣减的信用分（不足 1 小时按 1 小时计）。 */
    public abstract int overduePenaltyPerHour();

    /** 使用提示，用于客户端展示。 */
    public abstract String usageTip();

    public boolean isAvailable() {
        return status == EquipmentStatus.AVAILABLE;
    }

    public void changeStatus(EquipmentStatus newStatus) {
        if (newStatus == null) {
            throw new IllegalArgumentException("设备状态不能为空");
        }
        this.status = newStatus;
    }

    public void fillLabName(String labName) {
        this.labName = labName;
    }

    public Long getId() {
        return id;
    }

    public String getAssetCode() {
        return assetCode;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public Long getLabId() {
        return labId;
    }

    public EquipmentStatus getStatus() {
        return status;
    }

    public String getLabName() {
        return labName;
    }
}
