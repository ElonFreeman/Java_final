package edu.cjsy.labres.domain;

import java.time.LocalDateTime;

/** 信用分变动流水（审计记录）。 */
public class CreditLog {

    private final Long id;
    private final Long userId;
    private final Long reservationId;
    private final int delta;
    private final int balanceAfter;
    private final String reason;
    private final LocalDateTime createdAt;
    private String userName;

    public CreditLog(Long id, Long userId, Long reservationId, int delta, int balanceAfter,
                     String reason, LocalDateTime createdAt) {
        this.id = id;
        this.userId = userId;
        this.reservationId = reservationId;
        this.delta = delta;
        this.balanceAfter = balanceAfter;
        this.reason = reason;
        this.createdAt = createdAt;
    }

    public void fillUserName(String userName) {
        this.userName = userName;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getReservationId() {
        return reservationId;
    }

    public int getDelta() {
        return delta;
    }

    public int getBalanceAfter() {
        return balanceAfter;
    }

    public String getReason() {
        return reason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getUserName() {
        return userName;
    }
}
