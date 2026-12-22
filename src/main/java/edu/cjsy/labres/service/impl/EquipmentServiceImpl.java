package edu.cjsy.labres.service.impl;

import edu.cjsy.labres.dao.DaoFactory;
import edu.cjsy.labres.dao.TransactionManager;
import edu.cjsy.labres.domain.Equipment;
import edu.cjsy.labres.domain.EquipmentStatus;
import edu.cjsy.labres.domain.EquipmentType;
import edu.cjsy.labres.domain.Lab;
import edu.cjsy.labres.domain.MaintenanceRecord;
import edu.cjsy.labres.domain.Reservation;
import edu.cjsy.labres.exception.NotFoundException;
import edu.cjsy.labres.service.EquipmentService;
import java.util.List;

/** 实验室与设备查询实现（只读事务）。 */
public class EquipmentServiceImpl implements EquipmentService {

    private final TransactionManager txManager;

    public EquipmentServiceImpl(TransactionManager txManager) {
        this.txManager = txManager;
    }

    @Override
    public List<Lab> listLabs() {
        return txManager.execute(conn -> new DaoFactory(conn).labDao().findAll());
    }

    @Override
    public Lab getLab(long labId) {
        return txManager.execute(conn -> new DaoFactory(conn).labDao().findById(labId))
                .orElseThrow(() -> new NotFoundException("实验室不存在：" + labId));
    }

    @Override
    public List<Equipment> search(Long labId, EquipmentType type, EquipmentStatus status) {
        return txManager.execute(conn -> new DaoFactory(conn).equipmentDao().search(labId, type, status));
    }

    @Override
    public Equipment getEquipment(long equipmentId) {
        return txManager.execute(conn -> new DaoFactory(conn).equipmentDao().findById(equipmentId))
                .orElseThrow(() -> new NotFoundException("设备不存在：" + equipmentId));
    }

    @Override
    public List<Reservation> listBlockingReservations(long equipmentId) {
        return txManager.execute(conn ->
                new DaoFactory(conn).reservationDao().findBlockingByEquipment(equipmentId));
    }

    @Override
    public List<MaintenanceRecord> listMaintenance(long equipmentId) {
        return txManager.execute(conn ->
                new DaoFactory(conn).maintenanceDao().findByEquipment(equipmentId));
    }
}
