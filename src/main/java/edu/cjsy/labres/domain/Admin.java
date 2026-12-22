package edu.cjsy.labres.domain;

/** 管理员：预约配额最宽松且不受信用分门槛限制，同时负责设备与维护管理。 */
public class Admin extends User {

    public static final int MAX_HOURS = 12;
    public static final int MAX_ACTIVE = 10;
    public static final int MAX_ADVANCE_DAYS = 30;

    public Admin(Long id, String username, String passwordHash, String realName, String department, int creditScore) {
        super(id, username, passwordHash, realName, department, creditScore);
    }

    @Override
    public Role role() {
        return Role.ADMIN;
    }

    @Override
    public int maxReservationHours() {
        return MAX_HOURS;
    }

    @Override
    public int maxActiveReservations() {
        return MAX_ACTIVE;
    }

    @Override
    public int maxAdvanceDays() {
        return MAX_ADVANCE_DAYS;
    }

    @Override
    public int minCreditToReserve() {
        return 0;
    }
}
