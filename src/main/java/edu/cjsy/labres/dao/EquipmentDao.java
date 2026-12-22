package edu.cjsy.labres.dao;

import edu.cjsy.labres.domain.Equipment;
import edu.cjsy.labres.domain.EquipmentStatus;
import edu.cjsy.labres.domain.EquipmentType;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** 设备数据访问接口。 */
public interface EquipmentDao {

    Optional<Equipment> findById(long id) throws SQLException;

    /** 在当前事务中锁定设备行（SELECT ... FOR UPDATE），防止并发预约冲突。 */
    Optional<Equipment> lockById(long id) throws SQLException;

    Optional<Equipment> findByAssetCode(String assetCode) throws SQLException;

    List<Equipment> search(Long labId, EquipmentType type, EquipmentStatus status) throws SQLException;

    long insert(Equipment equipment) throws SQLException;

    void update(Equipment equipment) throws SQLException;

    void updateStatus(long equipmentId, EquipmentStatus status) throws SQLException;
}
