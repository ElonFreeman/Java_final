package edu.cjsy.labres.client;

import edu.cjsy.labres.protocol.Response;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintStream;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 命令行客户端：登录后按角色展示菜单，通过 ServerConnection 调用远程服务端。 */
public class ConsoleClient {

    private final ServerConnection connection;
    private final BufferedReader in;
    private final PrintWriter out;
    /** 非交互演示模式下由本程序回显输入（终端本身会回显时不启用）。 */
    private final boolean echoInput = "true".equalsIgnoreCase(System.getenv("LABRES_CLI_ECHO"));
    private String token;
    private Map<String, Object> user;
    /** 同一登录会话内主菜单只完整显示一次，之后可用 h 重新显示，避免每次操作后刷屏。 */
    private boolean menuShown;
    /** 时间输入示例统一使用“明天”，避免示例日期已过期造成误解。 */
    private final String exampleDate = LocalDate.now().plusDays(1).toString();

    public ConsoleClient(ServerConnection connection, InputStream input, PrintStream output) {
        this.connection = connection;
        this.in = new BufferedReader(new InputStreamReader(input, StandardCharsets.UTF_8));
        this.out = new PrintWriter(new OutputStreamWriter(output, StandardCharsets.UTF_8), true);
    }

    public void run() {
        out.println("==============================================");
        out.println("        实验室设备预约与管理系统（客户端）");
        out.println("==============================================");
        try {
            boolean keepRunning = true;
            while (keepRunning) {
                keepRunning = token == null ? loginMenu() : mainMenu();
            }
            out.println("感谢使用，再见！");
        } catch (ExitException e) {
            out.println();
            out.println("输入结束，客户端退出。");
        }
    }

    // ============================ 登录与主菜单 ============================

    private boolean loginMenu() {
        out.println();
        out.println("---------------- 登录 ----------------");
        out.println("1. 登录（使用已有账号）");
        out.println("0. 退出程序");
        String choice = readLine("请输入编号（1=登录，0=退出程序）：").trim();
        if ("0".equals(choice)) {
            return false;
        }
        if (!"1".equals(choice)) {
            out.println("无效输入：“" + choice + "”。请输入 1 登录或 0 退出。");
            return true;
        }
        hint("演示账号：student01、teacher01、admin（口令见 README 4.5 节）。");
        String username = readLine("请输入用户名（如 student01；输入 q 取消登录）：").trim();
        if (username.isEmpty() || isCancel(username)) {
            out.println("已取消登录，返回上一级菜单。");
            return true;
        }
        String password = readPassword("请输入密码（输入时不会显示，输入完直接回车）：");
        if (password.isEmpty()) {
            out.println("密码为空，已返回上一级菜单。");
            return true;
        }
        Response resp = send("LOGIN", null, mapOf("username", username, "password", password));
        if (resp == null) {
            return true;
        }
        if (!resp.isSuccess()) {
            out.println("[登录失败] " + resp.getMessage());
            return true;
        }
        Map<String, Object> data = asMap(resp.getData());
        this.token = str(data.get("token"));
        this.user = asMap(data.get("user"));
        this.menuShown = false;
        out.println("[成功] 登录成功，欢迎 " + str(user.get("realName")) + "！");
        printUserSummary();
        return true;
    }

    private boolean mainMenu() {
        String role = str(user.get("role"));
        boolean admin = "ADMIN".equals(role);
        if (!menuShown) {
            printMainMenu(admin);
            menuShown = true;
        }
        String range = admin ? "1-13" : "1-9";
        String choice = readLine("请输入功能编号（" + range + "，0=退出程序，h=重新显示菜单）：").trim();
        if ("0".equals(choice)) {
            if (token != null) {
                send("LOGOUT", token, null);
            }
            return false;
        }
        if ("h".equalsIgnoreCase(choice) || "?".equals(choice) || "menu".equalsIgnoreCase(choice)) {
            printMainMenu(admin);
            return true;
        }
        try {
            if (admin) {
                return handleAdminChoice(choice);
            }
            return handleUserChoice(choice);
        } catch (CancelOperationException e) {
            out.println("已取消当前操作，返回主菜单。");
            return true;
        }
    }

    private void printMainMenu(boolean admin) {
        out.println();
        out.println("---------------- 主菜单 ----------------");
        printUserSummary();
        if (admin) {
            out.println(" 1. 查看实验室");
            out.println(" 2. 查询设备");
            out.println(" 3. 查看设备占用时段");
            out.println(" 4. 查看全部预约");
            out.println(" 5. 新增设备");
            out.println(" 6. 修改设备信息");
            out.println(" 7. 启用/停用设备");
            out.println(" 8. 登记维护时段");
            out.println(" 9. 查看全部维护记录");
            out.println("10. 用户列表");
            out.println("11. 调整用户信用分");
            out.println("12. 查看用户信用流水");
            out.println("13. 退出登录");
            out.println(" 0. 退出程序");
        } else {
            out.println(" 1. 查看实验室");
            out.println(" 2. 查询设备");
            out.println(" 3. 查看设备占用时段");
            out.println(" 4. 提交预约");
            out.println(" 5. 我的预约");
            out.println(" 6. 取消预约");
            out.println(" 7. 签到");
            out.println(" 8. 归还设备");
            out.println(" 9. 退出登录");
            out.println(" 0. 退出程序");
        }
        out.println("提示：输入菜单左侧的数字选择功能；输入 h 可再次显示本菜单。");
    }

    private boolean handleUserChoice(String choice) {
        switch (choice) {
            case "1" -> showLabs();
            case "2" -> queryEquipment();
            case "3" -> listSlots();
            case "4" -> reserve();
            case "5" -> myReservations();
            case "6" -> cancelReservation();
            case "7" -> checkIn();
            case "8" -> returnEquipment();
            case "9" -> logout();
            default -> out.println("无效输入：“" + choice + "”。请输入 1-9 中的功能编号（0 退出程序，h 显示菜单）。");
        }
        return true;
    }

    private boolean handleAdminChoice(String choice) {
        switch (choice) {
            case "1" -> showLabs();
            case "2" -> queryEquipment();
            case "3" -> listSlots();
            case "4" -> allReservations();
            case "5" -> adminAddEquipment();
            case "6" -> adminUpdateEquipment();
            case "7" -> adminSetEquipmentStatus();
            case "8" -> adminAddMaintenance();
            case "9" -> adminListMaintenance();
            case "10" -> adminListUsers();
            case "11" -> adminAdjustCredit();
            case "12" -> adminCreditLogs();
            case "13" -> logout();
            default -> out.println("无效输入：“" + choice + "”。请输入 1-13 中的功能编号（0 退出程序，h 显示菜单）。");
        }
        return true;
    }

    private void logout() {
        send("LOGOUT", token, null);
        token = null;
        user = null;
        menuShown = false;
        out.println("[成功] 已退出登录。");
    }

    // ============================ 查询类操作 ============================

    private void showLabs() {
        section("查看实验室");
        hint("请留意每行第一列的“编号”，后续按实验室筛选设备、新增设备时都会用到它。");
        Response resp = invoke("LIST_LABS", null);
        if (resp == null || !resp.isSuccess()) {
            return;
        }
        out.println("编号 | 实验室名称 | 位置 | 开放时间");
        for (Map<String, Object> lab : asList(resp.getData())) {
            out.println(num(lab.get("id")) + " | " + str(lab.get("name")) + " | " + str(lab.get("location"))
                    + " | " + str(lab.get("openTime")) + "-" + str(lab.get("closeTime")));
        }
    }

    private void queryEquipment() {
        section("查询设备");
        hintInput("下面 3 项都是可选的筛选条件，直接回车表示“全部”；实验室编号可参考上一步“查看实验室”的列表。");
        String labInput = readFilter("第 1 项 按实验室筛选，请输入实验室编号（如 1；直接回车或 0=全部实验室）：");
        if (!labInput.isEmpty() && !"0".equals(labInput) && !isDigits(labInput)) {
            out.println("实验室编号应为数字（如 1），已取消本次查询。");
            return;
        }
        String typeInput = readFilter("第 2 项 按设备类型筛选（输入 1=固定设备，2=便携设备，直接回车或 0=全部类型）：");
        if (!isOneOf(typeInput, "", "0", "1", "2")) {
            out.println("设备类型只能输入 1、2 或 0（直接回车=全部），已取消本次查询。");
            return;
        }
        String statusInput = readFilter("第 3 项 按设备状态筛选（输入 1=可用，2=已停用，直接回车或 0=全部状态）：");
        if (!isOneOf(statusInput, "", "0", "1", "2")) {
            out.println("设备状态只能输入 1、2 或 0（直接回车=全部），已取消本次查询。");
            return;
        }
        Map<String, Object> data = new LinkedHashMap<>();
        if (!labInput.isEmpty() && !"0".equals(labInput)) {
            data.put("labId", Long.parseLong(labInput));
        }
        if ("1".equals(typeInput)) {
            data.put("type", "FIXED");
        } else if ("2".equals(typeInput)) {
            data.put("type", "PORTABLE");
        }
        if ("1".equals(statusInput)) {
            data.put("status", "AVAILABLE");
        } else if ("2".equals(statusInput)) {
            data.put("status", "RETIRED");
        }
        Response resp = invoke("LIST_EQUIPMENT", data);
        if (resp == null || !resp.isSuccess()) {
            return;
        }
        List<Map<String, Object>> list = asList(resp.getData());
        if (list.isEmpty()) {
            out.println("没有符合条件的设备，可放宽筛选条件（如实验室或类型改输 0）后重试。");
            return;
        }
        out.println("编号 | 资产编号 | 名称 | 类别 | 类型 | 实验室 | 状态 | 单次上限 | 逾期/小时");
        for (Map<String, Object> eq : list) {
            out.println(num(eq.get("id")) + " | " + str(eq.get("assetCode")) + " | " + str(eq.get("name"))
                    + " | " + str(eq.get("category")) + " | " + str(eq.get("typeLabel")) + " | "
                    + str(eq.get("labName")) + " | " + str(eq.get("statusLabel")) + " | "
                    + num(eq.get("maxReservationHours")) + "h | 扣" + num(eq.get("overduePenaltyPerHour")) + "分");
        }
        hint("共 " + list.size() + " 台设备。后续“查看占用时段”“提交预约”等操作需要输入第一列“编号”的数字（不是资产编号）。");
        out.println("提示：固定设备在实验室内使用，便携设备可带出但须按时归还。");
    }

    private void listSlots() {
        section("查看设备占用时段");
        hintInput("请输入设备编号（“查询设备”结果中第一列“编号”的数字，如 1）；下面将列出该设备已被预约的时段与维护时段。");
        long equipmentId = readPositiveId("请输入设备编号（纯数字，如 1）：");
        Response resp = invoke("LIST_SLOTS", mapOf("equipmentId", equipmentId));
        if (resp == null || !resp.isSuccess()) {
            return;
        }
        Map<String, Object> data = asMap(resp.getData());
        out.println("设备 #" + equipmentId + " 的占用情况：");
        out.println("【已被占用的预约时段】");
        List<Map<String, Object>> reservations = asList(data.get("reservations"));
        if (reservations.isEmpty()) {
            out.println("（无）");
        }
        for (Map<String, Object> r : reservations) {
            out.println("#" + num(r.get("id")) + " | " + str(r.get("start")) + " ~ " + str(r.get("end"))
                    + " | " + str(r.get("userName")) + " | " + str(r.get("statusLabel")));
        }
        out.println("【维护时段】");
        List<Map<String, Object>> maintenances = asList(data.get("maintenances"));
        if (maintenances.isEmpty()) {
            out.println("（无）");
        }
        for (Map<String, Object> m : maintenances) {
            out.println("#" + num(m.get("id")) + " | " + str(m.get("start")) + " ~ " + str(m.get("end"))
                    + " | " + str(m.get("reason")));
        }
        hint("预约时请避开以上“已被占用”的时段与“维护时段”。");
    }

    private void myReservations() {
        section("我的预约");
        hint("第一列“预约号”可用于取消（6）、签到（7）、归还（8）；状态为“已预约/使用中/已逾期”的记录才可继续操作。");
        Response resp = invoke("MY_RESERVATIONS", null);
        if (resp == null || !resp.isSuccess()) {
            return;
        }
        printReservationList(asList(resp.getData()));
    }

    private void allReservations() {
        section("全部预约（管理员）");
        hint("第一列为“预约号”，其后依次为预约人、设备、时段、状态与签到/归还时间。");
        Response resp = invoke("ALL_RESERVATIONS", null);
        if (resp == null || !resp.isSuccess()) {
            return;
        }
        printReservationList(asList(resp.getData()));
    }

    // ============================ 预约类操作 ============================

    private void reserve() {
        section("提交预约");
        hintInput("请先通过 2. 查询设备、3. 查看设备占用时段 确认设备编号与空闲时段；时间须为 30 分钟整数倍，且在实验室开放时间内。");
        long equipmentId = readPositiveId("请输入要预约的设备编号（“查询设备”结果第一列“编号”的数字）：");
        String start = readInput("请输入开始时间（格式 yyyy-MM-dd HH:mm，例如 " + exampleDate + " 09:00）：");
        String end = readInput("请输入结束时间（格式 yyyy-MM-dd HH:mm，例如 " + exampleDate + " 11:00）：");
        Response resp = invoke("RESERVE", mapOf("equipmentId", equipmentId, "start", start, "end", end));
        if (resp != null && resp.isSuccess()) {
            printReservation(asMap(resp.getData()));
        }
    }

    private void cancelReservation() {
        section("取消预约");
        hintInput("仅状态为“已预约”且尚未开始的预约可以取消；预约号可先通过 5. 我的预约 查看（第一列）。");
        long reservationId = readPositiveId("请输入要取消的预约编号（“我的预约”第一列的数字）：");
        Response resp = invoke("CANCEL", mapOf("reservationId", reservationId));
        if (resp != null && resp.isSuccess()) {
            printReservation(asMap(resp.getData()));
        }
    }

    private void checkIn() {
        section("签到");
        hintInput("仅“已预约”状态、且已到开始时间 15 分钟内的预约可以签到；预约号可先通过 5. 我的预约 查看。");
        long reservationId = readPositiveId("请输入要签到的预约编号（“我的预约”第一列的数字）：");
        Response resp = invoke("CHECK_IN", mapOf("reservationId", reservationId));
        if (resp != null && resp.isSuccess()) {
            printReservation(asMap(resp.getData()));
        }
    }

    private void returnEquipment() {
        section("归还设备");
        hintInput("仅“使用中”或“已逾期”的预约可以归还，逾期将按小时扣减信用分；预约号可先通过 5. 我的预约 查看。");
        long reservationId = readPositiveId("请输入要归还的预约编号（“我的预约”第一列的数字）：");
        Response resp = invoke("RETURN", mapOf("reservationId", reservationId));
        if (resp != null && resp.isSuccess()) {
            Map<String, Object> data = asMap(resp.getData());
            Map<String, Object> reservation = asMap(data.get("reservation"));
            out.println("预约 #" + num(reservation.get("id")) + " 已归还，设备：" + str(reservation.get("equipmentName"))
                    + "，归还时间：" + str(reservation.get("returnedAt")));
            out.println("逾期分钟数：" + num(data.get("overdueMinutes"))
                    + "，本次扣分：" + num(data.get("penalty"))
                    + "，当前信用分：" + num(data.get("creditAfter")));
        }
    }

    // ============================ 管理员操作 ============================

    private void adminAddEquipment() {
        section("新增设备（管理员）");
        hintInput("请依次填写以下 5 项；资产编号须唯一（如 PC-A301-05），设备类型只能输入 1 或 2，实验室编号见“查看实验室”。");
        String assetCode = readInput("第 1 项 请输入资产编号（唯一，如 PC-A301-05）：");
        String name = readInput("第 2 项 请输入设备名称（如 绘图板）：");
        String category = readInput("第 3 项 请输入设备类别（如 外设、仪器仪表）：");
        String typeInput = readInput("第 4 项 请输入设备类型（1=固定设备，2=便携设备）：");
        if (!"1".equals(typeInput) && !"2".equals(typeInput)) {
            out.println("设备类型只能输入 1 或 2，已取消新增。");
            return;
        }
        String type = "2".equals(typeInput) ? "PORTABLE" : "FIXED";
        long labId = readPositiveId("第 5 项 请输入所属实验室编号（“查看实验室”第一列的数字）：");
        Response resp = invoke("ADMIN_ADD_EQUIPMENT", mapOf("assetCode", assetCode, "name", name,
                "category", category, "type", type, "labId", labId));
        if (resp != null && resp.isSuccess()) {
            printEquipment(asMap(resp.getData()));
        }
    }

    private void adminUpdateEquipment() {
        section("修改设备信息（管理员）");
        hintInput("请先通过 2. 查询设备 确认设备编号；名称、类别、实验室须填写完整（不是只填要改的），状态直接回车表示保持不变。");
        long equipmentId = readPositiveId("请输入要修改的设备编号（“查询设备”第一列的数字）：");
        String name = readInput("请输入修改后的设备名称（整体替换）：");
        String category = readInput("请输入修改后的设备类别：");
        long labId = readPositiveId("请输入修改后的所属实验室编号（“查看实验室”第一列的数字）：");
        String statusInput = readInputKeepBlank("请选择修改后的设备状态（1=可用，2=停用，直接回车=保持不变）：");
        if (!isOneOf(statusInput, "", "1", "2")) {
            out.println("状态只能输入 1、2 或直接回车，已取消修改。");
            return;
        }
        Map<String, Object> data = mapOf("equipmentId", equipmentId, "name", name,
                "category", category, "labId", labId);
        if ("1".equals(statusInput)) {
            data.put("status", "AVAILABLE");
        } else if ("2".equals(statusInput)) {
            data.put("status", "RETIRED");
        }
        Response resp = invoke("ADMIN_UPDATE_EQUIPMENT", data);
        if (resp != null && resp.isSuccess()) {
            printEquipment(asMap(resp.getData()));
        }
    }

    private void adminSetEquipmentStatus() {
        section("启用/停用设备（管理员）");
        hintInput("设备编号见“查询设备”第一列；停用后该设备不可再被预约，已有预约不受影响。");
        long equipmentId = readPositiveId("请输入要启用/停用的设备编号：");
        String statusInput = readInputKeepBlank("请输入目标状态（1=启用/可用，2=停用，直接回车=取消操作）：");
        if (statusInput.isEmpty()) {
            throw new CancelOperationException();
        }
        if (!"1".equals(statusInput) && !"2".equals(statusInput)) {
            out.println("状态只能输入 1（启用）或 2（停用），已取消操作。");
            return;
        }
        String status = "1".equals(statusInput) ? "AVAILABLE" : "RETIRED";
        Response resp = invoke("ADMIN_SET_EQUIPMENT_STATUS",
                mapOf("equipmentId", equipmentId, "status", status));
        if (resp != null && resp.isSuccess()) {
            printEquipment(asMap(resp.getData()));
        }
    }

    private void adminAddMaintenance() {
        section("登记维护时段（管理员）");
        hintInput("维护期间该设备不可被预约；设备编号见“查询设备”第一列，时间格式 yyyy-MM-dd HH:mm，且不能早于当前时间。");
        long equipmentId = readPositiveId("请输入要登记维护的设备编号：");
        String start = readInput("请输入维护开始时间（格式 yyyy-MM-dd HH:mm，例如 " + exampleDate + " 14:00）：");
        String end = readInput("请输入维护结束时间（格式 yyyy-MM-dd HH:mm，例如 " + exampleDate + " 16:00）：");
        String reason = readInput("请输入维护原因（如 例行校准）：");
        Response resp = invoke("ADMIN_ADD_MAINTENANCE", mapOf("equipmentId", equipmentId,
                "start", start, "end", end, "reason", reason));
        if (resp != null && resp.isSuccess()) {
            Map<String, Object> m = asMap(resp.getData());
            out.println("维护记录 #" + num(m.get("id")) + " | " + str(m.get("equipmentName")) + " | "
                    + str(m.get("start")) + " ~ " + str(m.get("end")) + " | " + str(m.get("reason")));
        }
    }

    private void adminListMaintenance() {
        section("全部维护记录（管理员）");
        hint("第一列为维护记录号，其后依次为设备、维护时段、原因与登记人。");
        Response resp = invoke("ADMIN_LIST_MAINTENANCE", null);
        if (resp == null || !resp.isSuccess()) {
            return;
        }
        List<Map<String, Object>> list = asList(resp.getData());
        if (list.isEmpty()) {
            out.println("暂无维护记录。");
            return;
        }
        out.println("维护号 | 设备 | 维护时段 | 原因 | 登记人");
        for (Map<String, Object> m : list) {
            out.println("#" + num(m.get("id")) + " | " + str(m.get("equipmentName")) + " | "
                    + str(m.get("start")) + " ~ " + str(m.get("end")) + " | " + str(m.get("reason"))
                    + " | 登记人：" + str(m.get("adminName")));
        }
    }

    private void adminListUsers() {
        section("用户列表（管理员）");
        hint("第一列“编号”即用户编号，供 11. 调整用户信用分 与 12. 查看用户信用流水 使用。");
        Response resp = invoke("ADMIN_LIST_USERS", null);
        if (resp == null || !resp.isSuccess()) {
            return;
        }
        out.println("编号 | 用户名 | 姓名 | 角色 | 院系 | 信用分 | 单次上限 | 有效预约上限 | 提前天数");
        for (Map<String, Object> u : asList(resp.getData())) {
            out.println(num(u.get("id")) + " | " + str(u.get("username")) + " | " + str(u.get("realName"))
                    + " | " + str(u.get("roleLabel")) + " | " + str(u.get("department")) + " | "
                    + num(u.get("creditScore")) + " | " + num(u.get("maxReservationHours")) + "h | "
                    + num(u.get("maxActiveReservations")) + " | " + num(u.get("maxAdvanceDays")));
        }
    }

    private void adminAdjustCredit() {
        section("调整用户信用分（管理员）");
        hintInput("用户编号见 10. 用户列表 第一列；调整分值正数为加分、负数为扣分（如 5 或 -10）；调整原因必填。");
        long targetUserId = readPositiveId("请输入目标用户编号（“用户列表”第一列的数字）：");
        long delta = readSignedInt("请输入调整分值（正数加分、负数扣分，如 5 或 -10）：");
        String reason = readInput("请输入调整原因（如 预约提醒扣分）：");
        Response resp = invoke("ADMIN_ADJUST_CREDIT", mapOf("targetUserId", targetUserId,
                "delta", delta, "reason", reason));
        if (resp != null && resp.isSuccess()) {
            Map<String, Object> u = asMap(resp.getData());
            out.println("用户 " + str(u.get("realName")) + "(" + str(u.get("username")) + ") 当前信用分："
                    + num(u.get("creditScore")));
        }
    }

    private void adminCreditLogs() {
        section("查看用户信用流水（管理员）");
        hintInput("用户编号见 10. 用户列表 第一列；将按时间从早到晚列出该用户的信用分变动记录。");
        long targetUserId = readPositiveId("请输入要查看信用流水的用户编号：");
        Response resp = invoke("ADMIN_CREDIT_LOGS", mapOf("targetUserId", targetUserId));
        if (resp == null || !resp.isSuccess()) {
            return;
        }
        List<Map<String, Object>> list = asList(resp.getData());
        if (list.isEmpty()) {
            out.println("该用户暂无信用分变动记录。");
            return;
        }
        out.println("流水号 | 时间 | 变动 | 变动后 | 原因");
        for (Map<String, Object> log : list) {
            out.println(num(log.get("id")) + " | " + str(log.get("createdAt")) + " | "
                    + (num(log.get("delta")) > 0 ? "+" : "") + num(log.get("delta")) + " | "
                    + num(log.get("balanceAfter")) + " | " + str(log.get("reason")));
        }
    }

    // ============================ 输出与输入辅助 ============================

    /** 每个子功能开始前打印分隔标题，让用户明确当前正在执行的操作。 */
    private void section(String title) {
        out.println();
        out.println("---------------- " + title + " ----------------");
    }

    /** 操作说明：告诉用户当前步骤该输入什么、从哪里获取编号。 */
    private void hint(String text) {
        out.println("提示：" + text);
    }

    /** 需要用户输入的操作用：在操作说明后统一告知如何取消，避免只能按 Ctrl+C。 */
    private void hintInput(String text) {
        out.println("提示：" + text);
        out.println("提示：输入 q 并回车可随时取消当前操作并返回主菜单（编号步骤也可输入 0 或直接回车取消）。");
    }

    private void printUserSummary() {
        out.println("当前用户：" + str(user.get("realName")) + "(" + str(user.get("username")) + ") | 角色："
                + str(user.get("roleLabel")) + " | 信用分：" + num(user.get("creditScore"))
                + " | 单次最长 " + num(user.get("maxReservationHours")) + "h，同时 "
                + num(user.get("maxActiveReservations")) + " 个有效预约，最多提前 "
                + num(user.get("maxAdvanceDays")) + " 天");
    }

    private void printReservationList(List<Map<String, Object>> list) {
        if (list.isEmpty()) {
            out.println("暂无预约记录。");
            return;
        }
        out.println("预约号 | 设备 | 时段 | 状态 | 签到时间 | 归还时间");
        for (Map<String, Object> r : list) {
            out.println(num(r.get("id")) + " | " + str(r.get("equipmentName")) + "(" + str(r.get("assetCode"))
                    + ") | " + str(r.get("start")) + " ~ " + str(r.get("end")) + " | "
                    + str(r.get("statusLabel")) + " | " + emptyDash(str(r.get("checkedInAt")))
                    + " | " + emptyDash(str(r.get("returnedAt"))));
        }
    }

    private void printReservation(Map<String, Object> r) {
        out.println("预约号 #" + num(r.get("id")) + " | 预约人：" + str(r.get("userName"))
                + " | 设备：" + str(r.get("equipmentName")) + "(" + str(r.get("assetCode")) + ")"
                + " | 时段：" + str(r.get("start")) + " ~ " + str(r.get("end"))
                + " | 状态：" + str(r.get("statusLabel")));
    }

    private void printEquipment(Map<String, Object> eq) {
        out.println("设备 #" + num(eq.get("id")) + " | " + str(eq.get("assetCode")) + " | " + str(eq.get("name"))
                + " | " + str(eq.get("typeLabel")) + " | 实验室：" + str(eq.get("labName"))
                + " | 状态：" + str(eq.get("statusLabel")) + " | 单次上限：" + num(eq.get("maxReservationHours"))
                + "h | 逾期每小时扣 " + num(eq.get("overduePenaltyPerHour")) + " 分");
    }

    private Response send(String action, String token, Map<String, Object> data) {
        try {
            return connection.send(action, token, data);
        } catch (IOException e) {
            out.println("[错误] 与服务器通信失败：" + e.getMessage());
            return null;
        }
    }

    /** 发送请求并打印统一成功/失败提示。 */
    private Response invoke(String action, Map<String, Object> data) {
        Response resp = send(action, token, data);
        if (resp == null) {
            return null;
        }
        if (resp.isSuccess()) {
            out.println("[成功] " + resp.getMessage());
        } else {
            out.println("[失败] " + resp.getMessage());
        }
        return resp;
    }

    /** 交互终端下使用 Console.readPassword 隐藏口令输入；重定向输入时可开启演示回显（口令以 ****** 显示）。 */
    private String readPassword(String prompt) {
        java.io.Console console = System.console();
        if (console != null) {
            out.print(prompt);
            out.flush();
            char[] chars = console.readPassword();
            if (chars == null) {
                throw new ExitException();
            }
            return new String(chars);
        }
        out.print(prompt);
        out.flush();
        String line = readRawLine();
        if (echoInput) {
            out.println("******");
        }
        return line;
    }

    private String readLine(String prompt) {
        out.print(prompt);
        out.flush();
        String line = readRawLine();
        if (echoInput) {
            out.println(line);
        }
        return line;
    }

    private String readRawLine() {
        try {
            String line = in.readLine();
            if (line == null) {
                throw new ExitException();
            }
            return line;
        } catch (IOException e) {
            throw new ExitException();
        }
    }

    /** 读取必填文本；直接回车或输入 q 视为取消当前操作。 */
    private String readInput(String prompt) {
        String text = readLine(prompt).trim();
        if (text.isEmpty() || isCancel(text)) {
            throw new CancelOperationException();
        }
        return text;
    }

    /** 读取可留空的文本（如“保持不变”）；仅输入 q 视为取消当前操作。 */
    private String readInputKeepBlank(String prompt) {
        String text = readLine(prompt).trim();
        if (isCancel(text)) {
            throw new CancelOperationException();
        }
        return text;
    }

    /** 读取筛选条件：直接回车保留“全部”语义，输入 q 取消当前操作。 */
    private String readFilter(String prompt) {
        String text = readLine(prompt).trim();
        if (isCancel(text)) {
            throw new CancelOperationException();
        }
        return text;
    }

    /** 读取正整数的编号（如设备编号、预约编号、用户编号）；输入 0、q 或直接回车取消。 */
    private long readPositiveId(String prompt) {
        while (true) {
            String text = readLine(prompt).trim();
            if (text.isEmpty() || isCancel(text) || "0".equals(text)) {
                throw new CancelOperationException();
            }
            try {
                long value = Long.parseLong(text);
                if (value < 0) {
                    out.println("编号应为大于 0 的数字（如 1），请重新输入；输入 q 或 0 可取消。");
                    continue;
                }
                return value;
            } catch (NumberFormatException e) {
                out.println("输入无效：“" + text + "”不是数字，请对照列表第一列的“编号”输入数字（如 1）；输入 q 可取消。");
            }
        }
    }

    /** 读取可正可负的整数（用于信用分调整分值）；输入 0、q 或直接回车取消。 */
    private long readSignedInt(String prompt) {
        while (true) {
            String text = readLine(prompt).trim();
            if (text.isEmpty() || isCancel(text) || "0".equals(text)) {
                throw new CancelOperationException();
            }
            try {
                return Long.parseLong(text);
            } catch (NumberFormatException e) {
                out.println("输入无效：“" + text + "”不是整数，请输入如 5 或 -10 这样的数字；输入 q 可取消。");
            }
        }
    }

    private static boolean isCancel(String text) {
        String value = text.trim();
        return "q".equalsIgnoreCase(value) || "quit".equalsIgnoreCase(value) || "cancel".equalsIgnoreCase(value);
    }

    private static boolean isDigits(String text) {
        for (int i = 0; i < text.length(); i++) {
            if (!Character.isDigit(text.charAt(i))) {
                return false;
            }
        }
        return !text.isEmpty();
    }

    private static boolean isOneOf(String value, String... allowed) {
        for (String option : allowed) {
            if (option.equals(value)) {
                return true;
            }
        }
        return false;
    }

    private static String emptyDash(String text) {
        return text == null || text.isEmpty() ? "-" : text;
    }

    private static Map<String, Object> mapOf(Object... keyValues) {
        Map<String, Object> map = new LinkedHashMap<>();
        for (int i = 0; i + 1 < keyValues.length; i += 2) {
            map.put(String.valueOf(keyValues[i]), keyValues[i + 1]);
        }
        return map;
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : new LinkedHashMap<>();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> asList(Object value) {
        List<Map<String, Object>> result = new ArrayList<>();
        if (value instanceof List<?> list) {
            for (Object item : list) {
                if (item instanceof Map<?, ?> map) {
                    result.add((Map<String, Object>) map);
                }
            }
        }
        return result;
    }

    private static String str(Object value) {
        return value == null ? "" : String.valueOf(value);
    }

    private static long num(Object value) {
        if (value instanceof Number number) {
            return number.longValue();
        }
        try {
            return Long.parseLong(String.valueOf(value));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private static final class ExitException extends RuntimeException {
    }

    /** 用户在子功能输入过程中主动取消（输入 q、0 或直接回车），由 mainMenu 捕获后返回主菜单。 */
    private static final class CancelOperationException extends RuntimeException {
        private static final long serialVersionUID = 1L;
    }
}
