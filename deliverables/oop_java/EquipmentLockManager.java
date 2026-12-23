package edu.cjsy.labres.service.support;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.locks.ReentrantLock;

/**
 * 设备级可重入锁管理器：同一台设备的预约/维护登记在 JVM 内串行执行，
 * 减少数据库行锁竞争；跨进程的最终一致性仍由数据库 SELECT ... FOR UPDATE 保证。
 */
public class EquipmentLockManager {

    private final ConcurrentHashMap<Long, ReentrantLock> locks = new ConcurrentHashMap<>();

    public ReentrantLock lockFor(long equipmentId) {
        return locks.computeIfAbsent(equipmentId, key -> new ReentrantLock());
    }
}
