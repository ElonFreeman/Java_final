package edu.cjsy.labres.domain;

/** 教师：单次最长 8 小时，同时 4 个有效预约，最多提前 7 天，信用分不低于 60。 */
public class Teacher extends User {

    public static final int MAX_HOURS = 8;
    public static final int MAX_ACTIVE = 4;
    public static final int MAX_ADVANCE_DAYS = 7;
    public static final int MIN_CREDIT = 60;

    public Teacher(Long id, String username, String passwordHash, String realName, String department, int creditScore) {
        super(id, username, passwordHash, realName, department, creditScore);
    }

    @Override
    public Role role() {
        return Role.TEACHER;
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
        return MIN_CREDIT;
    }
}
