package edu.cjsy.labres.domain;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

/** 实验室：包含位置与每日开放时段。 */
public class Lab {

    private final Long id;
    private final String name;
    private final String building;
    private final String roomNo;
    private final LocalTime openTime;
    private final LocalTime closeTime;

    public Lab(Long id, String name, String building, String roomNo, LocalTime openTime, LocalTime closeTime) {
        this.id = id;
        this.name = name;
        this.building = building;
        this.roomNo = roomNo;
        this.openTime = openTime;
        this.closeTime = closeTime;
    }

    public LocalDateTime openAt(LocalDate date) {
        return date.atTime(openTime);
    }

    public LocalDateTime closeAt(LocalDate date) {
        return date.atTime(closeTime);
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getBuilding() {
        return building;
    }

    public String getRoomNo() {
        return roomNo;
    }

    public LocalTime getOpenTime() {
        return openTime;
    }

    public LocalTime getCloseTime() {
        return closeTime;
    }

    public String getLocation() {
        return building + " " + roomNo;
    }
}
