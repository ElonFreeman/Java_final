package edu.cjsy.labres.service;

import edu.cjsy.labres.domain.Equipment;
import edu.cjsy.labres.domain.EquipmentStatus;
import edu.cjsy.labres.domain.EquipmentType;
import edu.cjsy.labres.domain.Lab;
import edu.cjsy.labres.domain.MaintenanceRecord;
import edu.cjsy.labres.domain.Reservation;
import java.util.List;

/** 实验室与设备查询服务。 */
public interface EquipmentService {

    List<Lab> listLabs();

    Lab getLab(long labId);

    List<Equipment> search(Long labId, EquipmentType type, EquipmentStatus status);

    Equipment getEquipment(long equipmentId);

    /** 某设备当前占用时段的预约。 */
    List<Reservation> listBlockingReservations(long equipmentId);

    /** 某设备的维护记录。 */
    List<MaintenanceRecord> listMaintenance(long equipmentId);
}
