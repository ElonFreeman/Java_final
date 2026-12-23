package edu.cjsy.labres.service;

import edu.cjsy.labres.domain.CreditLog;
import edu.cjsy.labres.domain.Equipment;
import edu.cjsy.labres.domain.EquipmentStatus;
import edu.cjsy.labres.domain.EquipmentType;
import edu.cjsy.labres.domain.MaintenanceRecord;
import edu.cjsy.labres.domain.User;
import java.time.LocalDateTime;
import java.util.List;

/** 管理员业务接口（内部校验管理员身份）。 */
public interface AdminService {

    Equipment addEquipment(long adminUserId, String assetCode, String name, String category,
                           EquipmentType type, long labId);

    Equipment updateEquipment(long adminUserId, long equipmentId, String name, String category,
                              long labId, EquipmentStatus status);

    Equipment setEquipmentStatus(long adminUserId, long equipmentId, EquipmentStatus status);

    MaintenanceRecord addMaintenance(long adminUserId, long equipmentId, LocalDateTime start,
                                     LocalDateTime end, String reason);

    User adjustCredit(long adminUserId, long targetUserId, int delta, String reason);

    List<User> listUsers(long adminUserId);

    List<CreditLog> listCreditLogs(long adminUserId, long targetUserId);

    List<MaintenanceRecord> listAllMaintenance(long adminUserId);
}
