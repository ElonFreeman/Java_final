package edu.cjsy.labres.dao;

import edu.cjsy.labres.domain.MaintenanceRecord;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** 设备维护记录数据访问接口。 */
public interface MaintenanceDao {

    long insert(MaintenanceRecord record) throws SQLException;

    Optional<MaintenanceRecord> findById(long id) throws SQLException;

    List<MaintenanceRecord> findByEquipment(long equipmentId) throws SQLException;

    List<MaintenanceRecord> findAll() throws SQLException;
}
