package edu.cjsy.labres.domain;

/**
 * 用户抽象基类：封装三类角色共有的属性，并通过抽象方法声明角色差异化的预约配额。
 * 子类 {@link Student}、{@link Teacher}、{@link Admin} 分别给出各自规则（多态）。
 */
public abstract class User {

    private final Long id;
    private final String username;
    private final String passwordHash;
    private final String realName;
    private final String department;
    private int creditScore;

    protected User(Long id, String username, String passwordHash, String realName, String department, int creditScore) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.realName = realName;
        this.department = department;
        this.creditScore = Math.max(0, Math.min(100, creditScore));
    }

    public abstract Role role();

    /** 单次预约最长小时数。 */
    public abstract int maxReservationHours();

    /** 同时可持有的有效预约数上限。 */
    public abstract int maxActiveReservations();

    /** 最多可提前预约的天数。 */
    public abstract int maxAdvanceDays();

    /** 允许预约的最低信用分。 */
    public abstract int minCreditToReserve();

    /** 按增减值调整信用分并限制在 [0,100]，返回调整后的分数。 */
    public int applyCreditDelta(int delta) {
        this.creditScore = Math.max(0, Math.min(100, creditScore + delta));
        return this.creditScore;
    }

    public boolean canReserveByCredit() {
        return creditScore >= minCreditToReserve();
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getRealName() {
        return realName;
    }

    public String getDepartment() {
        return department;
    }

    public int getCreditScore() {
        return creditScore;
    }
}
