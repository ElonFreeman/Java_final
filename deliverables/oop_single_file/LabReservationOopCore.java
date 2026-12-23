/*
 * 实验室设备预约与管理系统 —— 面向对象核心业务逻辑（单文件展示版）
 *
 * 说明：本文件由工程中的真实源码按“领域模型 + 策略接口与实现 + 异常体系 + 时间工具”合并而成，
 * 便于在只允许上传单个 .java 文件的场景下完整展示继承、封装、多态与接口实现。
 * 完整的业务服务实现（ReservationServiceImpl）、管理员服务、JDBC DAO 等见工程源码。
 */

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.List;

/** 用户角色。 */
enum Role {
    STUDENT("学生"),
    TEACHER("教师"),
    ADMIN("管理员");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}

/**
 * 用户抽象基类：封装三类角色共有的属性，并通过抽象方法声明角色差异化的预约配额。
 * 子类 {@link Student}、{@link Teacher}、{@link Admin} 分别给出各自规则（多态）。
 */
abstract class User {

    private final Long id;
    private final String username;
    private final String passwordHash;
    private final String realName;
    private final String department;
    private int creditScore;

    protected User(Long id, String username, String passwordHash, String realName, String department, int creditScore) {
        this.id = id;
        this.username = username;
        this.passwordHash = passwordHash;
        this.realName = realName;
        this.department = department;
        this.creditScore = Math.max(0, Math.min(100, creditScore));
    }

    public abstract Role role();

    /** 单次预约最长小时数。 */
    public abstract int maxReservationHours();

    /** 同时可持有的有效预约数上限。 */
    public abstract int maxActiveReservations();

    /** 最多可提前预约的天数。 */
    public abstract int maxAdvanceDays();

    /** 允许预约的最低信用分。 */
    public abstract int minCreditToReserve();

    /** 按增减值调整信用分并限制在 [0,100]，返回调整后的分数。 */
    public int applyCreditDelta(int delta) {
        this.creditScore = Math.max(0, Math.min(100, creditScore + delta));
        return this.creditScore;
    }

    public boolean canReserveByCredit() {
        return creditScore >= minCreditToReserve();
    }

    public Long getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public String getRealName() {
        return realName;
    }

    public String getDepartment() {
        return department;
    }

    public int getCreditScore() {
        return creditScore;
    }
}

/** 学生：单次最长 4 小时，同时 2 个有效预约，最多提前 3 天，信用分不低于 60。 */
class Student extends User {

    public static final int MAX_HOURS = 4;
    public static final int MAX_ACTIVE = 2;
    public static final int MAX_ADVANCE_DAYS = 3;
    public static final int MIN_CREDIT = 60;

    public Student(Long id, String username, String passwordHash, String realName, String department, int creditScore) {
        super(id, username, passwordHash, realName, department, creditScore);
    }

    @Override
    public Role role() {
        return Role.STUDENT;
    }

    @Override
    public int maxReservationHours() {
        return MAX_HOURS;
    }

    @Override
    public int maxActiveReservations() {
        return MAX_ACTIVE;
    }

    @Override
    public int maxAdvanceDays() {
        return MAX_ADVANCE_DAYS;
    }

    @Override
    public int minCreditToReserve() {
        return MIN_CREDIT;
    }
}

/** 教师：单次最长 8 小时，同时 4 个有效预约，最多提前 7 天，信用分不低于 60。 */
class Teacher extends User {

    public static final int MAX_HOURS = 8;
    public static final int MAX_ACTIVE = 4;
    public static final int MAX_ADVANCE_DAYS = 7;
    public static final int MIN_CREDIT = 60;

    public Teacher(Long id, String username, String passwordHash, String realName, String department, int creditScore) {
        super(id, username, passwordHash, realName, department, creditScore);
    }

    @Override
    public Role role() {
        return Role.TEACHER;
    }

    @Override
    public int maxReservationHours() {
        return MAX_HOURS;
    }

    @Override
    public int maxActiveReservations() {
        return MAX_ACTIVE;
    }

    @Override
    public int maxAdvanceDays() {
        return MAX_ADVANCE_DAYS;
    }

    @Override
    public int minCreditToReserve() {
        return MIN_CREDIT;
    }
}

/** 管理员：预约配额最宽松且不受信用分门槛限制，同时负责设备与维护管理。 */
class Admin extends User {

    public static final int MAX_HOURS = 12;
    public static final int MAX_ACTIVE = 10;
    public static final int MAX_ADVANCE_DAYS = 30;

    public Admin(Long id, String username, String passwordHash, String realName, String department, int creditScore) {
        super(id, username, passwordHash, realName, department, creditScore);
    }

    @Override
    public Role role() {
        return Role.ADMIN;
    }

    @Override
    public int maxReservationHours() {
        return MAX_HOURS;
    }

    @Override
    public int maxActiveReservations() {
        return MAX_ACTIVE;
    }

    @Override
    public int maxAdvanceDays() {
        return MAX_ADVANCE_DAYS;
    }

    @Override
    public int minCreditToReserve() {
        return 0;
    }
}

/** 设备类型：固定设备与便携设备在 Java 中对应不同子类。 */
enum EquipmentType {
    FIXED("固定设备"),
    PORTABLE("便携设备");

    private final String label;

    EquipmentType(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}

/** 设备状态。 */
enum EquipmentStatus {
    AVAILABLE("可用"),
    RETIRED("已停用");

    private final String label;

    EquipmentStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }
}

/**
 * 设备抽象基类。不同类型设备共用编号、名称、所属实验室、状态等属性，
 * 通过抽象方法体现最长可约时长、逾期计费标准和用法提示的差异（多态）。
 */
abstract class Equipment {

    private final Long id;
    private final String assetCode;
    private final String name;
    private final String category;
    private final Long labId;
    private EquipmentStatus status;
    /** 由 DAO 联表查询填充的展示字段，不参与业务判断。 */
    private String labName;

    protected Equipment(Long id, String assetCode, String name, String category,
                        Long labId, EquipmentStatus status) {
        this.id = id;
        this.assetCode = assetCode;
        this.name = name;
        this.category = category;
        this.labId = labId;
        this.status = status == null ? EquipmentStatus.AVAILABLE : status;
    }

    public abstract EquipmentType type();

    /** 该类型设备单次预约的最长小时数。 */
    public abstract int maxReservationHours();

    /** 逾期归还时每满 1 小时扣减的信用分（不足 1 小时按 1 小时计）。 */
    public abstract int overduePenaltyPerHour();

    /** 使用提示，用于客户端展示。 */
    public abstract String usageTip();

    public boolean isAvailable() {
        return status == EquipmentStatus.AVAILABLE;
    }

    public void changeStatus(EquipmentStatus newStatus) {
        if (newStatus == null) {
            throw new IllegalArgumentException("设备状态不能为空");
        }
        this.status = newStatus;
    }

    public void fillLabName(String labName) {
        this.labName = labName;
    }

    public Long getId() {
        return id;
    }

    public String getAssetCode() {
        return assetCode;
    }

    public String getName() {
        return name;
    }

    public String getCategory() {
        return category;
    }

    public Long getLabId() {
        return labId;
    }

    public EquipmentStatus getStatus() {
        return status;
    }

    public String getLabName() {
        return labName;
    }
}

/** 固定设备（如示波器、工作站）：须在实验室内使用，单次最长 8 小时，逾期每小时扣 2 分。 */
class FixedEquipment extends Equipment {

    public static final int MAX_HOURS = 8;
    public static final int PENALTY_PER_HOUR = 2;

    public FixedEquipment(Long id, String assetCode, String name, String category,
                          Long labId, EquipmentStatus status) {
        super(id, assetCode, name, category, labId, status);
    }

    @Override
    public EquipmentType type() {
        return EquipmentType.FIXED;
    }

    @Override
    public int maxReservationHours() {
        return MAX_HOURS;
    }

    @Override
    public int overduePenaltyPerHour() {
        return PENALTY_PER_HOUR;
    }

    @Override
    public String usageTip() {
        return "固定设备须在实验室内使用，用毕请及时归还/释放工位";
    }
}

/** 便携设备（如开发板、投影仪）：可带出实验室，单次最长 12 小时，逾期每小时扣 5 分。 */
class PortableEquipment extends Equipment {

    public static final int MAX_HOURS = 12;
    public static final int PENALTY_PER_HOUR = 5;

    public PortableEquipment(Long id, String assetCode, String name, String category,
                             Long labId, EquipmentStatus status) {
        super(id, assetCode, name, category, labId, status);
    }

    @Override
    public EquipmentType type() {
        return EquipmentType.PORTABLE;
    }

    @Override
    public int maxReservationHours() {
        return MAX_HOURS;
    }

    @Override
    public int overduePenaltyPerHour() {
        return PENALTY_PER_HOUR;
    }

    @Override
    public String usageTip() {
        return "便携设备可带出实验室，请妥善保管并按期归还";
    }
}

/** 预约状态及允许的状态迁移判断。 */
enum ReservationStatus {
    RESERVED("已预约"),
    IN_USE("使用中"),
    OVERDUE("已逾期"),
    COMPLETED("已完成"),
    CANCELLED("已取消"),
    NO_SHOW("未签到");

    private final String label;

    ReservationStatus(String label) {
        this.label = label;
    }

    public String label() {
        return label;
    }

    /** 是否占用设备时段（用于冲突检测与有效预约计数）。 */
    public boolean blocksSlot() {
        return this == RESERVED || this == IN_USE || this == OVERDUE;
    }

    public boolean canCheckIn() {
        return this == RESERVED;
    }

    public boolean canReturn() {
        return this == IN_USE || this == OVERDUE;
    }
}

/**
 * 预约实体，状态迁移与合法性判断封装在实体内部：
 * RESERVED → IN_USE（签到）/ CANCELLED（取消）/ NO_SHOW（超时未签到）；
 * IN_USE → OVERDUE（超时未还）→ COMPLETED（归还）；IN_USE → COMPLETED。
 */
class Reservation {

    private final Long id;
    private final Long userId;
    private final Long equipmentId;
    private final LocalDateTime startTime;
    private final LocalDateTime endTime;
    private ReservationStatus status;
    private LocalDateTime checkedInAt;
    private LocalDateTime returnedAt;
    private final LocalDateTime createdAt;

    /** 联表展示字段。 */
    private String userName;
    private String equipmentName;
    private String assetCode;

    public Reservation(Long id, Long userId, Long equipmentId, LocalDateTime startTime, LocalDateTime endTime,
                       ReservationStatus status, LocalDateTime checkedInAt, LocalDateTime returnedAt,
                       LocalDateTime createdAt) {
        this.id = id;
        this.userId = userId;
        this.equipmentId = equipmentId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.status = status;
        this.checkedInAt = checkedInAt;
        this.returnedAt = returnedAt;
        this.createdAt = createdAt;
    }

    /** 新建一个“已预约”状态的预约（尚未持久化，id 为 null）。 */
    public static Reservation create(Long userId, Long equipmentId, LocalDateTime startTime, LocalDateTime endTime,
                                     LocalDateTime createdAt) {
        return new Reservation(null, userId, equipmentId, startTime, endTime,
                ReservationStatus.RESERVED, null, null, createdAt);
    }

    /** 签到：仅 RESERVED 且处于 [开始, 开始+宽限期] 内允许。 */
    public void checkIn(LocalDateTime now, int graceMinutes) {
        if (status != ReservationStatus.RESERVED) {
            throw new ConflictException("当前预约状态为“" + status.label() + "”，不可签到");
        }
        if (now.isBefore(startTime)) {
            throw new ValidationException("未到预约开始时间，不能签到");
        }
        LocalDateTime deadline = startTime.plusMinutes(graceMinutes);
        if (now.isAfter(deadline)) {
            throw new ValidationException("已超过签到宽限期（开始后 " + graceMinutes + " 分钟）");
        }
        this.status = ReservationStatus.IN_USE;
        this.checkedInAt = now;
    }

    /** 取消：仅未开始的 RESERVED 预约可取消。 */
    public void cancel(LocalDateTime now) {
        if (status != ReservationStatus.RESERVED) {
            throw new ConflictException("仅“已预约”状态可取消，当前为“" + status.label() + "”");
        }
        if (!now.isBefore(startTime)) {
            throw new ValidationException("预约已开始，不能取消");
        }
        this.status = ReservationStatus.CANCELLED;
    }

    /** 归还/结束使用：仅 IN_USE 或 OVERDUE 可归还。 */
    public void finish(LocalDateTime now) {
        if (!status.canReturn()) {
            throw new ConflictException("当前预约状态为“" + status.label() + "”，不可归还");
        }
        this.status = ReservationStatus.COMPLETED;
        this.returnedAt = now;
    }

    /** 定时任务标记未签到。 */
    public void markNoShow() {
        if (status != ReservationStatus.RESERVED) {
            throw new ConflictException("仅“已预约”状态可标记未签到，当前为“" + status.label() + "”");
        }
        this.status = ReservationStatus.NO_SHOW;
    }

    /** 定时任务标记逾期（尚未归还）。 */
    public void markOverdue() {
        if (status != ReservationStatus.IN_USE) {
            throw new ConflictException("仅“使用中”状态可标记逾期，当前为“" + status.label() + "”");
        }
        this.status = ReservationStatus.OVERDUE;
    }

    /** 相对结束时间的逾期分钟数；未逾期返回 0。 */
    public long overdueMinutes(LocalDateTime now) {
        if (!now.isAfter(endTime)) {
            return 0;
        }
        return Duration.between(endTime, now).toMinutes();
    }

    public boolean overlaps(LocalDateTime otherStart, LocalDateTime otherEnd) {
        return TimeUtil.overlaps(startTime, endTime, otherStart, otherEnd);
    }

    public boolean isBlocking() {
        return status.blocksSlot();
    }

    public boolean isOwnedBy(Long ownerId) {
        return ownerId != null && ownerId.equals(userId);
    }

    /** 追加联表展示字段。 */
    public void attachDisplayInfo(String userName, String equipmentName, String assetCode) {
        this.userName = userName;
        this.equipmentName = equipmentName;
        this.assetCode = assetCode;
    }

    public Long getId() {
        return id;
    }

    public Long getUserId() {
        return userId;
    }

    public Long getEquipmentId() {
        return equipmentId;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public ReservationStatus getStatus() {
        return status;
    }

    public LocalDateTime getCheckedInAt() {
        return checkedInAt;
    }

    public LocalDateTime getReturnedAt() {
        return returnedAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getUserName() {
        return userName;
    }

    public String getEquipmentName() {
        return equipmentName;
    }

    public String getAssetCode() {
        return assetCode;
    }
}

/** 实验室：包含位置与每日开放时段。 */
class Lab {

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

/** 设备维护记录：维护时段内设备不可被预约。 */
class MaintenanceRecord {

    private final Long id;
    private final Long equipmentId;
    private final Long adminId;
    private final LocalDateTime startTime;
    private final LocalDateTime endTime;
    private final String reason;
    private final LocalDateTime createdAt;
    private String equipmentName;
    private String adminName;

    public MaintenanceRecord(Long id, Long equipmentId, Long adminId, LocalDateTime startTime,
                             LocalDateTime endTime, String reason, LocalDateTime createdAt) {
        this.id = id;
        this.equipmentId = equipmentId;
        this.adminId = adminId;
        this.startTime = startTime;
        this.endTime = endTime;
        this.reason = reason;
        this.createdAt = createdAt;
    }

    public boolean overlaps(LocalDateTime otherStart, LocalDateTime otherEnd) {
        return TimeUtil.overlaps(startTime, endTime, otherStart, otherEnd);
    }

    public void attachDisplayInfo(String equipmentName, String adminName) {
        this.equipmentName = equipmentName;
        this.adminName = adminName;
    }

    public Long getId() {
        return id;
    }

    public Long getEquipmentId() {
        return equipmentId;
    }

    public Long getAdminId() {
        return adminId;
    }

    public LocalDateTime getStartTime() {
        return startTime;
    }

    public LocalDateTime getEndTime() {
        return endTime;
    }

    public String getReason() {
        return reason;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public String getEquipmentName() {
        return equipmentName;
    }

    public String getAdminName() {
        return adminName;
    }
}

/** 预约规则策略接口：校验通过返回，不通过抛出业务异常。可替换为不同规则实现。 */
interface ReservationPolicy {

    void validate(ReservationContext context);
}

/**
 * 预约校验上下文：由业务层在事务内加载后传给策略，避免策略直接访问数据库。
 */
record ReservationContext(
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

/**
 * 默认预约规则实现：依次校验设备状态、时间格式与开放时段、时长配额、
 * 信用分、有效预约数量、维护时段与已有预约冲突。
 */
class DefaultReservationPolicy implements ReservationPolicy {

    public static final int SLOT_MINUTES = 30;

    @Override
    public void validate(ReservationContext ctx) {
        User user = ctx.user();
        Equipment equipment = ctx.equipment();
        LocalDateTime start = ctx.start();
        LocalDateTime end = ctx.end();
        LocalDateTime now = ctx.now();

        if (!equipment.isAvailable()) {
            throw new ConflictException("设备“" + equipment.getName() + "”已停用，无法预约");
        }
        if (start == null || end == null) {
            throw new ValidationException("预约开始时间和结束时间不能为空");
        }
        if (!end.isAfter(start)) {
            throw new ValidationException("结束时间必须晚于开始时间");
        }
        if (!TimeUtil.isHalfHourAligned(start) || !TimeUtil.isHalfHourAligned(end)) {
            throw new ValidationException("预约时间必须以 " + SLOT_MINUTES + " 分钟为单位（整点或半点）");
        }
        if (start.isBefore(now)) {
            throw new ValidationException("不能预约过去的时间");
        }
        if (!start.toLocalDate().equals(end.toLocalDate())) {
            throw new ValidationException("预约必须在同一天内完成（跨天预约暂不支持）");
        }
        LocalDate date = start.toLocalDate();
        if (start.isBefore(ctx.lab().openAt(date)) || end.isAfter(ctx.lab().closeAt(date))) {
            throw new ValidationException("预约时间必须在实验室开放时段 " + ctx.lab().getOpenTime()
                    + "–" + ctx.lab().getCloseTime() + " 内");
        }
        if (start.isAfter(now.plusDays(user.maxAdvanceDays()))) {
            throw new ValidationException("最多只能提前 " + user.maxAdvanceDays() + " 天预约");
        }

        long minutes = Duration.between(start, end).toMinutes();
        int maxHours = Math.min(user.maxReservationHours(), equipment.maxReservationHours());
        if (minutes > maxHours * 60L) {
            throw new ValidationException("单次预约时长不能超过 " + maxHours + " 小时");
        }

        if (user.getCreditScore() < user.minCreditToReserve()) {
            throw new ValidationException("信用分 " + user.getCreditScore() + " 低于预约门槛 "
                    + user.minCreditToReserve() + "，暂不能预约（当前角色：" + user.role().label() + "）");
        }
        if (ctx.activeReservations() >= user.maxActiveReservations()) {
            throw new ConflictException("有效预约数已达上限（" + user.maxActiveReservations() + " 个），请先取消或归还");
        }

        for (MaintenanceRecord record : ctx.maintenances()) {
            if (record.overlaps(start, end)) {
                throw new ConflictException("该时段设备处于维护期（" + record.getReason() + "），无法预约");
            }
        }
        for (Reservation existing : ctx.existingReservations()) {
            if (existing.isBlocking() && existing.overlaps(start, end)) {
                throw new ConflictException("该时段已被预约，请选择其他时段");
            }
        }
    }
}

/** 信用处罚策略接口：返回负数表示扣分。 */
interface PenaltyPolicy {

    /** 未签到（NO_SHOW）扣分。 */
    int noShowPenalty();

    /** 逾期归还扣分：按设备类型差异化费率、不足 1 小时按 1 小时计并设置上限。 */
    int overduePenalty(Equipment equipment, long overdueMinutes);
}

/** 默认处罚策略：未签到扣 10 分；逾期按设备费率每满 1 小时扣分，单次最多扣 20 分。 */
class DefaultPenaltyPolicy implements PenaltyPolicy {

    public static final int NO_SHOW_PENALTY = -10;
    public static final int MAX_OVERDUE_PENALTY = -20;

    @Override
    public int noShowPenalty() {
        return NO_SHOW_PENALTY;
    }

    @Override
    public int overduePenalty(Equipment equipment, long overdueMinutes) {
        if (overdueMinutes <= 0) {
            return 0;
        }
        long hours = (overdueMinutes + 59) / 60;
        int penalty = (int) Math.min((long) equipment.overduePenaltyPerHour() * hours, (long) -MAX_OVERDUE_PENALTY);
        return -penalty;
    }
}

/** 业务通知接口：预约成功、取消、扣分等事件的通知出口，便于替换为站内信或消息队列实现。 */
interface NotificationSender {

    /**
     * @param recipient 接收人展示名（如“张浩(student01)”）
     * @param title     通知标题
     * @param content   通知内容
     */
    void send(String recipient, String title, String content);
}

/** 控制台通知实现：在服务端控制台输出业务事件。 */
class ConsoleNotificationSender implements NotificationSender {

    @Override
    public void send(String recipient, String title, String content) {
        System.out.println("[通知] " + recipient + " | " + title + "：" + content);
    }
}

/**
 * 业务异常基类：携带机器可读错误码，由协议层统一转换为失败响应。
 */
class BusinessException extends RuntimeException {

    private final String code;

    public BusinessException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}

/** 参数或业务规则校验失败。 */
class ValidationException extends BusinessException {

    public ValidationException(String message) {
        super("VALIDATION_ERROR", message);
    }
}

/** 资源状态冲突（重复预约、唯一约束冲突等）。 */
class ConflictException extends BusinessException {

    public ConflictException(String message) {
        super("CONFLICT", message);
    }
}

/** 目标资源不存在。 */
class NotFoundException extends BusinessException {

    public NotFoundException(String message) {
        super("NOT_FOUND", message);
    }
}

/** 无权限执行该操作。 */
class PermissionException extends BusinessException {

    public PermissionException(String message) {
        super("FORBIDDEN", message);
    }
}

/** 时间处理工具：统一分钟精度格式、半小时对齐判断与区间重叠判断。 */
final class TimeUtil {

    private static final DateTimeFormatter FORMATTER =
            DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm").withResolverStyle(ResolverStyle.STRICT);

    private TimeUtil() {
    }

    public static String format(LocalDateTime time) {
        return time == null ? "" : time.format(FORMATTER);
    }

    public static LocalDateTime parse(String text) {
        if (text == null || text.isBlank()) {
            throw new ValidationException("时间不能为空，格式应为 yyyy-MM-dd HH:mm");
        }
        try {
            return LocalDateTime.parse(text.trim(), FORMATTER);
        } catch (DateTimeParseException e) {
            throw new ValidationException("时间格式应为 yyyy-MM-dd HH:mm，当前值：" + text);
        }
    }

    /** 是否为整点或半点（秒、纳秒为 0）。 */
    public static boolean isHalfHourAligned(LocalDateTime time) {
        return time != null && time.getMinute() % 30 == 0 && time.getSecond() == 0 && time.getNano() == 0;
    }

    /** 半开区间 [start1, end1) 与 [start2, end2) 是否重叠（端点相接不算重叠）。 */
    public static boolean overlaps(LocalDateTime start1, LocalDateTime end1,
                                   LocalDateTime start2, LocalDateTime end2) {
        return start1.isBefore(end2) && start2.isBefore(end1);
    }

    public static long minutesBetween(LocalDateTime from, LocalDateTime to) {
        return Duration.between(from, to).toMinutes();
    }
}

/**
 * 演示入口：用一个可运行的最小场景展示各面向对象设计点。
 */
public class LabReservationOopCore {

    public static void main(String[] args) {
        LocalDateTime now = LocalDateTime.of(2026, 12, 24, 8, 30);
        LocalDateTime start = LocalDateTime.of(2026, 12, 25, 9, 0);
        LocalDateTime end = LocalDateTime.of(2026, 12, 25, 11, 0);

        Lab lab = new Lab(1L, "计算机基础实验室", "实验楼A", "A301",
                LocalTime.of(8, 0), LocalTime.of(22, 0));
        Equipment fixed = new FixedEquipment(1L, "OSC-A301-01", "数字示波器",
                "仪器仪表", lab.getId(), EquipmentStatus.AVAILABLE);
        Equipment portable = new PortableEquipment(2L, "EQP-A405-01", "嵌入式开发板套件",
                "开发套件", lab.getId(), EquipmentStatus.AVAILABLE);

        User student = new Student(1L, "student01", "hash", "张三", "计科1班", 100);
        User teacher = new Teacher(2L, "teacher01", "hash", "李老师", "计算机系", 100);
        User admin = new Admin(3L, "admin", "hash", "赵管理", "实验中心", 100);
        User lowCredit = new Student(4L, "student03", "hash", "王五", "计科1班", 55);

        System.out.println("=== 1. 用户继承体系与多态 ===");
        for (User user : List.<User>of(student, teacher, admin)) {
            System.out.println(user.role().label() + " " + user.getRealName()
                    + "：单次≤" + user.maxReservationHours() + "小时，同时≤"
                    + user.maxActiveReservations() + "个，提前≤" + user.maxAdvanceDays()
                    + "天，最低信用" + user.minCreditToReserve());
        }

        System.out.println();
        System.out.println("=== 2. 设备继承体系与多态 ===");
        for (Equipment equipment : List.<Equipment>of(fixed, portable)) {
            System.out.println(equipment.type().label() + " " + equipment.getName()
                    + "：单次≤" + equipment.maxReservationHours() + "小时，逾期扣"
                    + equipment.overduePenaltyPerHour() + "分/小时；" + equipment.usageTip());
        }

        System.out.println();
        System.out.println("=== 3. 预约策略校验（ReservationPolicy） ===");
        ReservationPolicy policy = new DefaultReservationPolicy();
        tryReserve("学生预约固定设备 09:00-11:00", policy,
                context(student, fixed, lab, start, end, now, List.of()));
        tryReserve("学生预约 09:00-14:00（5 小时，超过单次上限）", policy,
                context(student, fixed, lab, start, start.plusHours(5), now, List.of()));

        Reservation existing = Reservation.create(student.getId(), fixed.getId(), start, end, now);
        tryReserve("学生预约与已有预约 09:00-11:00 重叠", policy,
                context(student, fixed, lab, start, end, now, List.of(existing)));
        tryReserve("信用分 55 的学生预约", policy,
                context(lowCredit, fixed, lab, start, end, now, List.of()));
        tryReserve("学生预约已停用设备", policy,
                context(student, stoppedEquipment(), lab, start, end, now, List.of()));

        System.out.println();
        System.out.println("=== 4. 预约状态机（Reservation 封装状态迁移） ===");
        Reservation reservation = Reservation.create(student.getId(), fixed.getId(), start, end, now);
        System.out.println("新建后状态：" + reservation.getStatus().label());
        reservation.checkIn(start.plusMinutes(5), 15);
        System.out.println("开始后 5 分钟签到：" + reservation.getStatus().label());
        reservation.finish(start.plusHours(3));
        System.out.println("使用 3 小时后归还：" + reservation.getStatus().label());
        try {
            reservation.checkIn(start.plusMinutes(10), 15);
        } catch (BusinessException e) {
            System.out.println("[拒绝] 已完成预约再次签到：" + e.getMessage());
        }

        System.out.println();
        System.out.println("=== 5. 处罚策略（PenaltyPolicy，按设备类型多态计费） ===");
        PenaltyPolicy penaltyPolicy = new DefaultPenaltyPolicy();
        System.out.println("固定设备逾期 90 分钟：" + penaltyPolicy.overduePenalty(fixed, 90) + " 分");
        System.out.println("便携设备逾期 90 分钟：" + penaltyPolicy.overduePenalty(portable, 90) + " 分");
        System.out.println("按时归还（逾期 0 分钟）：" + penaltyPolicy.overduePenalty(portable, 0) + " 分");
        System.out.println("未签到：" + penaltyPolicy.noShowPenalty() + " 分");
    }

    private static Equipment stoppedEquipment() {
        return new FixedEquipment(9L, "DPR-B201-01", "3D打印机",
                "加工设备", 1L, EquipmentStatus.RETIRED);
    }

    private static ReservationContext context(User user, Equipment equipment, Lab lab,
                                              LocalDateTime start, LocalDateTime end,
                                              LocalDateTime now, List<Reservation> existing) {
        return new ReservationContext(user, equipment, lab, start, end, now,
                existing, List.of(), existing.size());
    }

    private static void tryReserve(String label, ReservationPolicy policy, ReservationContext context) {
        try {
            policy.validate(context);
            System.out.println("[通过] " + label);
        } catch (BusinessException e) {
            System.out.println("[拒绝] " + label + " → " + e.getMessage());
        }
    }
}
