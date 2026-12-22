package edu.cjsy.labres.server;

import edu.cjsy.labres.config.AppContext;
import edu.cjsy.labres.domain.EquipmentStatus;
import edu.cjsy.labres.domain.EquipmentType;
import edu.cjsy.labres.domain.Role;
import edu.cjsy.labres.domain.User;
import edu.cjsy.labres.exception.BusinessException;
import edu.cjsy.labres.exception.PermissionException;
import edu.cjsy.labres.exception.ValidationException;
import edu.cjsy.labres.protocol.Request;
import edu.cjsy.labres.protocol.Response;
import edu.cjsy.labres.server.SessionManager.Session;
import edu.cjsy.labres.service.dto.ReturnResult;
import edu.cjsy.labres.util.TimeUtil;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.logging.Level;
import java.util.logging.Logger;

/** 请求路由：鉴权、参数解析、调用业务层并把结果映射为统一响应。 */
public class RequestRouter {

    private static final Logger LOG = Logger.getLogger(RequestRouter.class.getName());

    private final AppContext context;
    private final SessionManager sessions;

    public RequestRouter(AppContext context, SessionManager sessions) {
        this.context = context;
        this.sessions = sessions;
    }

    public Response handle(Request request) {
        try {
            if (request == null || request.action() == null || request.action().isBlank()) {
                throw new ValidationException("缺少 action 字段");
            }
            String action = request.action().trim().toUpperCase(Locale.ROOT);
            if ("PING".equals(action)) {
                return Response.ok("pong", Map.of("time",
                        TimeUtil.format(LocalDateTime.now(context.clock()))));
            }
            if ("LOGIN".equals(action)) {
                return login(request);
            }
            if ("LOGOUT".equals(action)) {
                sessions.remove(request.token());
                return Response.ok("已退出登录", null);
            }
            Session session = sessions.require(request.token());
            return switch (action) {
                case "LIST_LABS" -> listLabs();
                case "LIST_EQUIPMENT" -> listEquipment(request);
                case "LIST_SLOTS" -> listSlots(request);
                case "RESERVE" -> reserve(session, request);
                case "CANCEL" -> cancel(session, request);
                case "CHECK_IN" -> checkIn(session, request);
                case "RETURN" -> returnEquipment(session, request);
                case "MY_RESERVATIONS" -> myReservations(session);
                case "ALL_RESERVATIONS" -> allReservations(session);
                case "ADMIN_ADD_EQUIPMENT" -> addEquipment(session, request);
                case "ADMIN_UPDATE_EQUIPMENT" -> updateEquipment(session, request);
                case "ADMIN_SET_EQUIPMENT_STATUS" -> setEquipmentStatus(session, request);
                case "ADMIN_ADD_MAINTENANCE" -> addMaintenance(session, request);
                case "ADMIN_LIST_MAINTENANCE" -> listAllMaintenance(session);
                case "ADMIN_LIST_USERS" -> listUsers(session);
                case "ADMIN_ADJUST_CREDIT" -> adjustCredit(session, request);
                case "ADMIN_CREDIT_LOGS" -> creditLogs(session, request);
                default -> throw new ValidationException("未知操作：" + action);
            };
        } catch (BusinessException e) {
            return Response.error(e.getCode(), e.getMessage());
        } catch (Exception e) {
            LOG.log(Level.SEVERE, "处理请求失败", e);
            return Response.error("INTERNAL_ERROR", "服务器内部错误，请稍后重试");
        }
    }

    private Response login(Request request) {
        String username = request.requireString("username");
        String password = request.requireString("password");
        User user = context.authService().login(username, password);
        Session session = sessions.create(user);
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("token", session.token());
        data.put("user", ResponseMapper.userMap(user));
        return Response.ok("登录成功", data);
    }

    private Response listLabs() {
        List<Map<String, Object>> data = context.equipmentService().listLabs().stream()
                .map(ResponseMapper::labMap).toList();
        return Response.ok("查询成功", data);
    }

    private Response listEquipment(Request request) {
        Long labId = request.optionalLong("labId");
        EquipmentType type = parseType(request.optionalString("type"), false);
        EquipmentStatus status = parseStatus(request.optionalString("status"), false);
        List<Map<String, Object>> data = context.equipmentService().search(labId, type, status).stream()
                .map(ResponseMapper::equipmentMap).toList();
        return Response.ok("查询成功", data);
    }

    private Response listSlots(Request request) {
        long equipmentId = request.requireLong("equipmentId");
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("reservations", context.equipmentService().listBlockingReservations(equipmentId).stream()
                .map(ResponseMapper::reservationMap).toList());
        data.put("maintenances", context.equipmentService().listMaintenance(equipmentId).stream()
                .map(ResponseMapper::maintenanceMap).toList());
        return Response.ok("查询成功", data);
    }

    private Response reserve(Session session, Request request) {
        long equipmentId = request.requireLong("equipmentId");
        LocalDateTime start = request.requireTime("start");
        LocalDateTime end = request.requireTime("end");
        var reservation = context.reservationService().reserve(session.userId(), equipmentId, start, end);
        return Response.ok("预约成功", ResponseMapper.reservationMap(reservation));
    }

    private Response cancel(Session session, Request request) {
        long reservationId = request.requireLong("reservationId");
        var reservation = context.reservationService().cancel(session.userId(), reservationId);
        return Response.ok("取消成功", ResponseMapper.reservationMap(reservation));
    }

    private Response checkIn(Session session, Request request) {
        long reservationId = request.requireLong("reservationId");
        var reservation = context.reservationService().checkIn(session.userId(), reservationId);
        return Response.ok("签到成功", ResponseMapper.reservationMap(reservation));
    }

    private Response returnEquipment(Session session, Request request) {
        long reservationId = request.requireLong("reservationId");
        ReturnResult result = context.reservationService().finish(session.userId(), reservationId);
        return Response.ok("归还成功", ResponseMapper.returnResultMap(result));
    }

    private Response myReservations(Session session) {
        List<Map<String, Object>> data = context.reservationService().listMine(session.userId()).stream()
                .map(ResponseMapper::reservationMap).toList();
        return Response.ok("查询成功", data);
    }

    private Response allReservations(Session session) {
        requireAdmin(session);
        List<Map<String, Object>> data = context.reservationService().listAll().stream()
                .map(ResponseMapper::reservationMap).toList();
        return Response.ok("查询成功", data);
    }

    private Response addEquipment(Session session, Request request) {
        var equipment = context.adminService().addEquipment(session.userId(),
                request.requireString("assetCode"), request.requireString("name"),
                request.requireString("category"), parseType(request.requireString("type"), true),
                request.requireLong("labId"));
        return Response.ok("设备新增成功", ResponseMapper.equipmentMap(equipment));
    }

    private Response updateEquipment(Session session, Request request) {
        var equipment = context.adminService().updateEquipment(session.userId(),
                request.requireLong("equipmentId"), request.requireString("name"),
                request.requireString("category"), request.requireLong("labId"),
                parseStatus(request.optionalString("status"), false));
        return Response.ok("设备修改成功", ResponseMapper.equipmentMap(equipment));
    }

    private Response setEquipmentStatus(Session session, Request request) {
        var equipment = context.adminService().setEquipmentStatus(session.userId(),
                request.requireLong("equipmentId"), parseStatus(request.requireString("status"), true));
        return Response.ok("设备状态已更新", ResponseMapper.equipmentMap(equipment));
    }

    private Response addMaintenance(Session session, Request request) {
        var record = context.adminService().addMaintenance(session.userId(),
                request.requireLong("equipmentId"), request.requireTime("start"),
                request.requireTime("end"), request.requireString("reason"));
        return Response.ok("维护时段登记成功", ResponseMapper.maintenanceMap(record));
    }

    private Response listAllMaintenance(Session session) {
        requireAdmin(session);
        List<Map<String, Object>> data = context.adminService().listAllMaintenance(session.userId()).stream()
                .map(ResponseMapper::maintenanceMap).toList();
        return Response.ok("查询成功", data);
    }

    private Response listUsers(Session session) {
        List<Map<String, Object>> data = context.adminService().listUsers(session.userId()).stream()
                .map(ResponseMapper::userMap).toList();
        return Response.ok("查询成功", data);
    }

    private Response adjustCredit(Session session, Request request) {
        User user = context.adminService().adjustCredit(session.userId(),
                request.requireLong("targetUserId"), request.requireInt("delta"),
                request.requireString("reason"));
        return Response.ok("信用分调整成功，当前 " + user.getCreditScore() + " 分",
                ResponseMapper.userMap(user));
    }

    private Response creditLogs(Session session, Request request) {
        long targetUserId = request.requireLong("targetUserId");
        List<Map<String, Object>> data = context.adminService().listCreditLogs(session.userId(), targetUserId)
                .stream().map(ResponseMapper::creditLogMap).toList();
        return Response.ok("查询成功", data);
    }

    private void requireAdmin(Session session) {
        if (session.role() != Role.ADMIN) {
            throw new PermissionException("仅管理员可执行该操作");
        }
    }

    private EquipmentType parseType(String text, boolean required) {
        if (text == null || text.isBlank()) {
            if (required) {
                throw new ValidationException("缺少参数：type");
            }
            return null;
        }
        try {
            return EquipmentType.valueOf(text.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ValidationException("设备类型只能是 FIXED 或 PORTABLE");
        }
    }

    private EquipmentStatus parseStatus(String text, boolean required) {
        if (text == null || text.isBlank()) {
            if (required) {
                throw new ValidationException("缺少参数：status");
            }
            return null;
        }
        try {
            return EquipmentStatus.valueOf(text.trim().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            throw new ValidationException("设备状态只能是 AVAILABLE 或 RETIRED");
        }
    }
}
