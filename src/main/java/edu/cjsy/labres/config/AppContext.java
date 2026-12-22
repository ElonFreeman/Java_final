package edu.cjsy.labres.config;

import edu.cjsy.labres.dao.TransactionManager;
import edu.cjsy.labres.service.AdminService;
import edu.cjsy.labres.service.AuthService;
import edu.cjsy.labres.service.EquipmentService;
import edu.cjsy.labres.service.ReservationService;
import edu.cjsy.labres.service.ReservationTaskService;
import edu.cjsy.labres.service.impl.AdminServiceImpl;
import edu.cjsy.labres.service.impl.AuthServiceImpl;
import edu.cjsy.labres.service.impl.EquipmentServiceImpl;
import edu.cjsy.labres.service.impl.ReservationServiceImpl;
import edu.cjsy.labres.service.impl.ReservationTaskServiceImpl;
import edu.cjsy.labres.service.notify.ConsoleNotificationSender;
import edu.cjsy.labres.service.notify.NoopNotificationSender;
import edu.cjsy.labres.service.notify.NotificationSender;
import edu.cjsy.labres.service.policy.DefaultPenaltyPolicy;
import edu.cjsy.labres.service.policy.DefaultReservationPolicy;
import edu.cjsy.labres.service.policy.PenaltyPolicy;
import edu.cjsy.labres.service.policy.ReservationPolicy;
import edu.cjsy.labres.service.support.EquipmentLockManager;
import edu.cjsy.labres.util.AppConfig;
import java.time.Clock;

/** 应用上下文：手工装配 DAO/策略/服务，集中管理单例依赖，便于服务端与测试复用。 */
public final class AppContext {

    private final AppConfig config;
    private final Clock clock;
    private final int graceMinutes;
    private final EquipmentLockManager lockManager = new EquipmentLockManager();
    private final ReservationPolicy reservationPolicy = new DefaultReservationPolicy();
    private final PenaltyPolicy penaltyPolicy = new DefaultPenaltyPolicy();
    private final AuthService authService;
    private final EquipmentService equipmentService;
    private final ReservationService reservationService;
    private final AdminService adminService;
    private final ReservationTaskService taskService;

    public AppContext(AppConfig config, Clock clock) {
        this(config, clock, config.consoleNotification()
                ? new ConsoleNotificationSender() : new NoopNotificationSender());
    }

    public AppContext(AppConfig config, Clock clock, NotificationSender notifier) {
        this.config = config;
        this.clock = clock;
        this.graceMinutes = config.graceMinutes();
        TransactionManager txManager = new TransactionManager();
        this.authService = new AuthServiceImpl(txManager);
        this.equipmentService = new EquipmentServiceImpl(txManager);
        this.reservationService = new ReservationServiceImpl(txManager, reservationPolicy, penaltyPolicy,
                lockManager, notifier, clock, graceMinutes);
        this.adminService = new AdminServiceImpl(txManager, lockManager, clock);
        this.taskService = new ReservationTaskServiceImpl(txManager, penaltyPolicy, notifier, clock, graceMinutes);
    }

    public AppConfig config() {
        return config;
    }

    public Clock clock() {
        return clock;
    }

    public int graceMinutes() {
        return graceMinutes;
    }

    public EquipmentLockManager lockManager() {
        return lockManager;
    }

    public AuthService authService() {
        return authService;
    }

    public EquipmentService equipmentService() {
        return equipmentService;
    }

    public ReservationService reservationService() {
        return reservationService;
    }

    public AdminService adminService() {
        return adminService;
    }

    public ReservationTaskService taskService() {
        return taskService;
    }
}
