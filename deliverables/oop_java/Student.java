package edu.cjsy.labres.domain;

/** 学生：单次最长 4 小时，同时 2 个有效预约，最多提前 3 天，信用分不低于 60。 */
public class Student extends User {

    public static final int MAX_HOURS = 4;
    public static final int MAX_ACTIVE = 2;
    public static final int MAX_ADVANCE_DAYS = 3;
    public static final int MIN_CREDIT = 60;

    public Student(Long id, String username, String passwordHash, String realName, String department, int creditScore) {
        super(id, username, passwordHash, realName, department, creditScore);
    }

    @Override
    public Role role() {
        return Role.STUDENT;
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
