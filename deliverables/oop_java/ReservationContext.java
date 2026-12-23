package edu.cjsy.labres.service.policy;

import edu.cjsy.labres.domain.Equipment;
import edu.cjsy.labres.domain.Lab;
import edu.cjsy.labres.domain.MaintenanceRecord;
import edu.cjsy.labres.domain.Reservation;
import edu.cjsy.labres.domain.User;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 预约校验上下文：由业务层在事务内加载后传给策略，避免策略直接访问数据库。
 */
public record ReservationContext(
        User user,
        Equipment equipment,
        Lab lab,
        LocalDateTime start,
        LocalDateTime end,
        LocalDateTime now,
        List<Reservation> existingReservations,
        List<MaintenanceRecord> maintenances,
        int activeReservations) {

    public ReservationContext {
        existingReservations = existingReservations == null ? List.of() : List.copyOf(existingReservations);
        maintenances = maintenances == null ? List.of() : List.copyOf(maintenances);
    }
}
