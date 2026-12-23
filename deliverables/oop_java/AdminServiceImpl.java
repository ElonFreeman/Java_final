package edu.cjsy.labres.service.impl;

import edu.cjsy.labres.dao.DaoFactory;
import edu.cjsy.labres.dao.TransactionManager;
import edu.cjsy.labres.domain.CreditLog;
import edu.cjsy.labres.domain.Equipment;
import edu.cjsy.labres.domain.EquipmentFactory;
import edu.cjsy.labres.domain.EquipmentStatus;
import edu.cjsy.labres.domain.EquipmentType;
import edu.cjsy.labres.domain.MaintenanceRecord;
import edu.cjsy.labres.domain.Reservation;
import edu.cjsy.labres.domain.Role;
import edu.cjsy.labres.domain.User;
import edu.cjsy.labres.exception.ConflictException;
import edu.cjsy.labres.exception.NotFoundException;
import edu.cjsy.labres.exception.PermissionException;
import edu.cjsy.labres.exception.ValidationException;
import edu.cjsy.labres.service.AdminService;
import edu.cjsy.labres.service.support.EquipmentLockManager;
import edu.cjsy.labres.util.TimeUtil;
import java.time.Clock;
import java.time.LocalDateTime;
import java.util.List;
import java.util.concurrent.locks.ReentrantLock;

/** 管理员业务实现：所有操作先校验管理员身份，并记录必要的审计信息。 */
public class AdminServiceImpl implements AdminService {

    private final TransactionManager txManager;
    private final EquipmentLockManager lockManager;
    private final Clock clock;

    public AdminServiceImpl(TransactionManager txManager, EquipmentLockManager lockManager, Clock clock) {
        this.txManager = txManager;
        this.lockManager = lockManager;
        this.clock = clock;
    }

    @Override
    public Equipment addEquipment(long adminUserId, String assetCode, String name, String category,
                                  EquipmentType type, long labId) {
        String code = requireText(assetCode, "资产编号");
        String eqName = requireText(name, "设备名称");
        String eqCategory = requireText(category, "设备类别");
        if (type == null) {
            throw new ValidationException("设备类型不能为空");
        }
        return txManager.execute(conn -> {
            DaoFactory dao = new DaoFactory(conn);
            requireAdmin(dao, adminUserId);
            dao.labDao().findById(labId).orElseThrow(() -> new NotFoundException("实验室不存在：" + labId));
            if (dao.equipmentDao().findByAssetCode(code).isPresent()) {
                throw new ConflictException("资产编号已存在：" + code);
            }
            Equipment equipment = EquipmentFactory.restore(null, code, eqName, eqCategory, type, labId,
                    EquipmentStatus.AVAILABLE);
            long id = dao.equipmentDao().insert(equipment);
            return dao.equipmentDao().findById(id)
                    .orElseThrow(() -> new NotFoundException("设备创建后未找到：" + id));
        });
    }

    @Override
    public Equipment updateEquipment(long adminUserId, long equipmentId, String name, String category,
                                     long labId, EquipmentStatus status) {
        String eqName = requireText(name, "设备名称");
        String eqCategory = requireText(category, "设备类别");
        return txManager.execute(conn -> {
            DaoFactory dao = new DaoFactory(conn);
            requireAdmin(dao, adminUserId);
            Equipment existing = dao.equipmentDao().lockById(equipmentId)
                    .orElseThrow(() -> new NotFoundException("设备不存在：" + equipmentId));
            dao.labDao().findById(labId).orElseThrow(() -> new NotFoundException("实验室不存在：" + labId));
            EquipmentStatus targetStatus = status == null ? existing.getStatus() : status;
            Equipment updated = EquipmentFactory.restore(existing.getId(), existing.getAssetCode(),
                    eqName, eqCategory, existing.type(), labId, targetStatus);
            dao.equipmentDao().update(updated);
            return dao.equipmentDao().findById(equipmentId)
                    .orElseThrow(() -> new NotFoundException("设备不存在：" + equipmentId));
        });
    }

    @Override
    public Equipment setEquipmentStatus(long adminUserId, long equipmentId, EquipmentStatus status) {
        if (status == null) {
            throw new ValidationException("设备状态不能为空");
        }
        return txManager.execute(conn -> {
            DaoFactory dao = new DaoFactory(conn);
            requireAdmin(dao, adminUserId);
            Equipment existing = dao.equipmentDao().lockById(equipmentId)
                    .orElseThrow(() -> new NotFoundException("设备不存在：" + equipmentId));
            existing.changeStatus(status);
            dao.equipmentDao().updateStatus(equipmentId, status);
            return dao.equipmentDao().findById(equipmentId)
                    .orElseThrow(() -> new NotFoundException("设备不存在：" + equipmentId));
        });
    }

    @Override
    public MaintenanceRecord addMaintenance(long adminUserId, long equipmentId, LocalDateTime start,
                                            LocalDateTime end, String reason) {
        String text = requireText(reason, "维护原因");
        LocalDateTime now = LocalDateTime.now(clock);
        if (start == null || end == null) {
            throw new ValidationException("维护开始时间和结束时间不能为空");
        }
        if (!end.isAfter(start)) {
            throw new ValidationException("维护结束时间必须晚于开始时间");
        }
        if (!TimeUtil.isHalfHourAligned(start) || !TimeUtil.isHalfHourAligned(end)) {
            throw new ValidationException("维护时间必须以 30 分钟为单位（整点或半点）");
        }
        if (start.isBefore(now)) {
            throw new ValidationException("维护开始时间不能早于当前时间");
        }
        ReentrantLock lock = lockManager.lockFor(equipmentId);
        lock.lock();
        try {
            return txManager.execute(conn -> {
                DaoFactory dao = new DaoFactory(conn);
                requireAdmin(dao, adminUserId);
                dao.equipmentDao().lockById(equipmentId)
                        .orElseThrow(() -> new NotFoundException("设备不存在：" + equipmentId));
                for (MaintenanceRecord record : dao.maintenanceDao().findByEquipment(equipmentId)) {
                    if (record.overlaps(start, end)) {
                        throw new ConflictException("该时段已存在维护记录，不能重复登记");
                    }
                }
                for (Reservation reservation : dao.reservationDao().findBlockingByEquipment(equipmentId)) {
                    if (reservation.isBlocking() && reservation.overlaps(start, end)) {
                        throw new ConflictException("该时段存在有效预约，不能登记维护");
                    }
                }
                MaintenanceRecord record = new MaintenanceRecord(null, equipmentId, adminUserId,
                        start, end, text, now);
                long id = dao.maintenanceDao().insert(record);
                return dao.maintenanceDao().findById(id)
                        .orElseThrow(() -> new NotFoundException("维护记录创建后未找到：" + id));
            });
        } finally {
            lock.unlock();
        }
    }

    @Override
    public User adjustCredit(long adminUserId, long targetUserId, int delta, String reason) {
        String text = requireText(reason, "调整原因");
        if (delta == 0) {
            throw new ValidationException("信用分调整值不能为 0");
        }
        LocalDateTime now = LocalDateTime.now(clock);
        return txManager.execute(conn -> {
            DaoFactory dao = new DaoFactory(conn);
            requireAdmin(dao, adminUserId);
            User target = dao.userDao().lockById(targetUserId)
                    .orElseThrow(() -> new NotFoundException("用户不存在：" + targetUserId));
            int before = target.getCreditScore();
            int after = target.applyCreditDelta(delta);
            int actualDelta = after - before;
            if (actualDelta == 0) {
                throw new ValidationException("信用分未发生变化（当前 " + before + " 分，已在有效区间边界）");
            }
            dao.userDao().updateCreditScore(targetUserId, after);
            dao.creditLogDao().insert(new CreditLog(null, targetUserId, null, actualDelta, after,
                    "管理员调整：" + text, now));
            return target;
        });
    }

    @Override
    public List<User> listUsers(long adminUserId) {
        return txManager.execute(conn -> {
            DaoFactory dao = new DaoFactory(conn);
            requireAdmin(dao, adminUserId);
            return dao.userDao().findAll();
        });
    }

    @Override
    public List<CreditLog> listCreditLogs(long adminUserId, long targetUserId) {
        return txManager.execute(conn -> {
            DaoFactory dao = new DaoFactory(conn);
            requireAdmin(dao, adminUserId);
            return dao.creditLogDao().findByUser(targetUserId);
        });
    }

    @Override
    public List<MaintenanceRecord> listAllMaintenance(long adminUserId) {
        return txManager.execute(conn -> {
            DaoFactory dao = new DaoFactory(conn);
            requireAdmin(dao, adminUserId);
            return dao.maintenanceDao().findAll();
        });
    }

    private void requireAdmin(DaoFactory dao, long adminUserId) throws java.sql.SQLException {
        User admin = dao.userDao().findById(adminUserId)
                .orElseThrow(() -> new PermissionException("仅管理员可执行该操作"));
        if (admin.role() != Role.ADMIN) {
            throw new PermissionException("仅管理员可执行该操作");
        }
    }

    private String requireText(String value, String fieldName) {
        if (value == null || value.isBlank()) {
            throw new ValidationException(fieldName + "不能为空");
        }
        return value.trim();
    }
}
