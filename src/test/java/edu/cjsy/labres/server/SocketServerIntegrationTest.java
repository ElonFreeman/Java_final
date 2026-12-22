package edu.cjsy.labres.server;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import edu.cjsy.labres.client.ServerConnection;
import edu.cjsy.labres.config.AppContext;
import edu.cjsy.labres.protocol.Response;
import edu.cjsy.labres.service.notify.NoopNotificationSender;
import edu.cjsy.labres.support.TestContexts;
import edu.cjsy.labres.support.TestDatabase;
import edu.cjsy.labres.support.TestFixture;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Socket 服务端端到端集成测试")
class SocketServerIntegrationTest {

    private static final DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

    private static LabServer server;
    private static int port;
    private static TestFixture fx;

    @BeforeAll
    static void startServer() throws IOException {
        TestDatabase.resetSchema();
        fx = TestFixture.createDefault();
        AppContext context = new AppContext(TestContexts.testConfig(), Clock.systemDefaultZone(),
                new NoopNotificationSender());
        server = new LabServer(0, TestContexts.testConfig(), context);
        server.start();
        port = server.getPort();
    }

    @AfterAll
    static void stopServer() {
        if (server != null) {
            server.stop();
        }
    }

    @BeforeEach
    void resetData() {
        TestDatabase.resetSchema();
        fx = TestFixture.createDefault();
        server.sessions().clear();
    }

    private record Login(ServerConnection connection, String token, Map<String, Object> user) {
    }

    private Login login(String username, String password) throws IOException {
        ServerConnection connection = new ServerConnection("127.0.0.1", port);
        Response response = connection.send("LOGIN", null,
                Map.of("username", username, "password", password));
        assertTrue(response.isSuccess(), "登录失败：" + response.getMessage());
        Map<String, Object> data = asMap(response.getData());
        return new Login(connection, String.valueOf(data.get("token")), asMap(data.get("user")));
    }

    private String tomorrow(int hour) {
        return LocalDate.now().plusDays(1).atTime(hour, 0).format(TIME_FORMAT);
    }

    @Test
    @DisplayName("IT-SOCK-01 心跳、未登录拦截、错误口令与退出登录使令牌失效")
    void pingAuthAndLogout() throws IOException {
        try (ServerConnection conn = new ServerConnection("127.0.0.1", port)) {
            Response pong = conn.send("PING", null, null);
            assertTrue(pong.isSuccess());
            assertEquals("pong", pong.getMessage());

            Response unauthorized = conn.send("MY_RESERVATIONS", null, null);
            assertFalse(unauthorized.isSuccess());
            assertEquals("AUTH_FAILED", unauthorized.getCode());

            Response badLogin = conn.send("LOGIN", null, Map.of("username", fx.studentUsername(), "password", "wrong"));
            assertFalse(badLogin.isSuccess());
            assertEquals("AUTH_FAILED", badLogin.getCode());
            assertEquals("用户名或密码错误", badLogin.getMessage());

            Response login = conn.send("LOGIN", null, Map.of("username", fx.studentUsername(), "password", "123456"));
            assertTrue(login.isSuccess());
            Map<String, Object> data = asMap(login.getData());
            String token = String.valueOf(data.get("token"));
            assertNotNull(token);
            assertEquals(32, token.length());
            Map<String, Object> user = asMap(data.get("user"));
            assertEquals("STUDENT", user.get("role"));
            assertEquals("测试" + fx.studentUsername(), user.get("realName"));

            Response mine = conn.send("MY_RESERVATIONS", token, null);
            assertTrue(mine.isSuccess());
            assertTrue(asList(mine.getData()).isEmpty());

            assertTrue(conn.send("LOGOUT", token, null).isSuccess());
            Response afterLogout = conn.send("MY_RESERVATIONS", token, null);
            assertFalse(afterLogout.isSuccess());
            assertEquals("AUTH_FAILED", afterLogout.getCode());

            Response fakeToken = conn.send("MY_RESERVATIONS", "not-a-real-token", null);
            assertEquals("AUTH_FAILED", fakeToken.getCode());
        }
    }

    @Test
    @DisplayName("IT-SOCK-02 学生端到端：查询实验室/设备、预约、冲突拒绝、时段查询与参数校验")
    void studentEndToEndFlow() throws IOException {
        Login first = login(fx.studentUsername(), "123456");
        Login second = login(fx.student2Username(), "123456");
        try (ServerConnection c1 = first.connection(); ServerConnection c2 = second.connection()) {
            Response labs = c1.send("LIST_LABS", first.token(), null);
            assertTrue(labs.isSuccess());
            List<Map<String, Object>> labList = asList(labs.getData());
            assertEquals(1, labList.size());
            assertEquals("测试实验室", labList.get(0).get("name"));

            Response equipmentAll = c1.send("LIST_EQUIPMENT", first.token(), null);
            assertEquals(2, asList(equipmentAll.getData()).size());
            Response equipmentPortable = c1.send("LIST_EQUIPMENT", first.token(), Map.of("type", "PORTABLE"));
            List<Map<String, Object>> portableList = asList(equipmentPortable.getData());
            assertEquals(1, portableList.size());
            assertEquals(fx.portableEquipmentId(), num(portableList.get(0).get("id")));
            assertEquals("便携设备", portableList.get(0).get("typeLabel"));

            Response badType = c1.send("LIST_EQUIPMENT", first.token(), Map.of("type", "UNKNOWN"));
            assertFalse(badType.isSuccess());
            assertEquals("VALIDATION_ERROR", badType.getCode());

            Map<String, Object> reserveData = new LinkedHashMap<>();
            reserveData.put("equipmentId", fx.fixedEquipmentId());
            reserveData.put("start", tomorrow(10));
            reserveData.put("end", tomorrow(11));
            Response reserved = c1.send("RESERVE", first.token(), reserveData);
            assertTrue(reserved.isSuccess(), reserved.getMessage());
            Map<String, Object> reservation = asMap(reserved.getData());
            long reservationId = num(reservation.get("id"));
            assertTrue(reservationId > 0);
            assertEquals("RESERVED", reservation.get("status"));
            assertEquals("测试示波器", reservation.get("equipmentName"));

            Response conflict = c2.send("RESERVE", second.token(), reserveData);
            assertFalse(conflict.isSuccess());
            assertEquals("CONFLICT", conflict.getCode());
            assertTrue(conflict.getMessage().contains("已被预约"));

            Response slots = c2.send("LIST_SLOTS", second.token(), Map.of("equipmentId", fx.fixedEquipmentId()));
            Map<String, Object> slotData = asMap(slots.getData());
            assertEquals(1, asList(slotData.get("reservations")).size());
            assertEquals(reservationId, num(asList(slotData.get("reservations")).get(0).get("id")));
            assertTrue(asList(slotData.get("maintenances")).isEmpty());

            assertEquals(1, asList(c1.send("MY_RESERVATIONS", first.token(), null).getData()).size());
            assertTrue(asList(c2.send("MY_RESERVATIONS", second.token(), null).getData()).isEmpty());

            Map<String, Object> adjacent = new LinkedHashMap<>(reserveData);
            adjacent.put("start", tomorrow(11));
            adjacent.put("end", tomorrow(12));
            assertTrue(c2.send("RESERVE", second.token(), adjacent).isSuccess());

            Response returnBeforeCheckIn = c1.send("RETURN", first.token(), Map.of("reservationId", reservationId));
            assertFalse(returnBeforeCheckIn.isSuccess());
            assertEquals("CONFLICT", returnBeforeCheckIn.getCode());

            Response unknown = c1.send("NO_SUCH_ACTION", first.token(), null);
            assertFalse(unknown.isSuccess());
            assertEquals("VALIDATION_ERROR", unknown.getCode());

            Response missing = c1.send("RESERVE", first.token(), Map.of("equipmentId", fx.fixedEquipmentId()));
            assertFalse(missing.isSuccess());
            assertEquals("VALIDATION_ERROR", missing.getCode());
            assertTrue(missing.getMessage().contains("缺少参数"));
        }
    }

    @Test
    @DisplayName("IT-SOCK-03 管理员端到端：权限隔离、设备维护、用户信用分与信用流水")
    void adminEndToEndFlow() throws IOException {
        Login admin = login(fx.adminUsername(), "123456");
        Login student = login(fx.studentUsername(), "123456");
        try (ServerConnection ca = admin.connection(); ServerConnection cs = student.connection()) {
            assertEquals("ADMIN", admin.user().get("role"));
            Response denied = cs.send("ALL_RESERVATIONS", student.token(), null);
            assertFalse(denied.isSuccess());
            assertEquals("FORBIDDEN", denied.getCode());
            assertTrue(asList(ca.send("ALL_RESERVATIONS", admin.token(), null).getData()).isEmpty());

            Response deniedUsers = cs.send("ADMIN_LIST_USERS", student.token(), null);
            assertEquals("FORBIDDEN", deniedUsers.getCode());
            Response users = ca.send("ADMIN_LIST_USERS", admin.token(), null);
            assertEquals(5, asList(users.getData()).size());

            Map<String, Object> creditData = new LinkedHashMap<>();
            creditData.put("targetUserId", fx.studentId());
            creditData.put("delta", -10);
            creditData.put("reason", "课堂违纪");
            Response adjusted = ca.send("ADMIN_ADJUST_CREDIT", admin.token(), creditData);
            assertTrue(adjusted.isSuccess(), adjusted.getMessage());
            assertEquals(90, num(asMap(adjusted.getData()).get("creditScore")));
            Response logs = ca.send("ADMIN_CREDIT_LOGS", admin.token(), Map.of("targetUserId", fx.studentId()));
            List<Map<String, Object>> logList = asList(logs.getData());
            assertEquals(1, logList.size());
            assertEquals(-10, num(logList.get(0).get("delta")));
            assertEquals(90, num(logList.get(0).get("balanceAfter")));

            Map<String, Object> addEq = new LinkedHashMap<>();
            addEq.put("assetCode", "SOCK-NEW-01");
            addEq.put("name", "新增便携设备");
            addEq.put("category", "测试");
            addEq.put("type", "PORTABLE");
            addEq.put("labId", fx.labId());
            Response added = ca.send("ADMIN_ADD_EQUIPMENT", admin.token(), addEq);
            assertTrue(added.isSuccess(), added.getMessage());
            long newEquipmentId = num(asMap(added.getData()).get("id"));
            Response dup = ca.send("ADMIN_ADD_EQUIPMENT", admin.token(), addEq);
            assertEquals("CONFLICT", dup.getCode());

            Response retired = ca.send("ADMIN_SET_EQUIPMENT_STATUS", admin.token(),
                    Map.of("equipmentId", newEquipmentId, "status", "RETIRED"));
            assertTrue(retired.isSuccess());
            assertEquals("RETIRED", asMap(retired.getData()).get("status"));

            Map<String, Object> maintenance = new LinkedHashMap<>();
            maintenance.put("equipmentId", fx.fixedEquipmentId());
            maintenance.put("start", tomorrow(14));
            maintenance.put("end", tomorrow(16));
            maintenance.put("reason", "季度保养");
            Response addedMaintenance = ca.send("ADMIN_ADD_MAINTENANCE", admin.token(), maintenance);
            assertTrue(addedMaintenance.isSuccess(), addedMaintenance.getMessage());

            Response slots = cs.send("LIST_SLOTS", student.token(), Map.of("equipmentId", fx.fixedEquipmentId()));
            assertEquals(1, asList(asMap(slots.getData()).get("maintenances")).size());
            assertEquals(1, asList(ca.send("ADMIN_LIST_MAINTENANCE", admin.token(), null).getData()).size());
            assertEquals("FORBIDDEN", cs.send("ADMIN_LIST_MAINTENANCE", student.token(), null).getCode());
        }
    }

    @Test
    @DisplayName("IT-SOCK-04 通过 Socket 归还逾期设备：返回逾期分钟/扣分/剩余信用分，重复归还失败")
    void returnOverdueViaSocket() throws IOException {
        // 去掉纳秒：MySQL DATETIME 不保存小数秒，避免写入时四舍五入造成分钟边界少 1 分钟
        LocalDateTime now = LocalDateTime.now().withNano(0);
        long reservationId = TestDatabase.insertReservation(fx.studentId(), fx.portableEquipmentId(),
                now.minusHours(2), now.minusMinutes(50), "IN_USE", now.minusHours(2), null);
        Login student = login(fx.studentUsername(), "123456");
        try (ServerConnection conn = student.connection()) {
            Response returned = conn.send("RETURN", student.token(), Map.of("reservationId", reservationId));
            assertTrue(returned.isSuccess(), returned.getMessage());
            Map<String, Object> data = asMap(returned.getData());
            assertTrue(num(data.get("overdueMinutes")) >= 50);
            assertEquals(-5, num(data.get("penalty")));
            assertEquals(95, num(data.get("creditAfter")));
            assertEquals("COMPLETED", asMap(data.get("reservation")).get("status"));
            assertEquals(95, TestDatabase.creditScore(fx.studentId()));

            Response again = conn.send("RETURN", student.token(), Map.of("reservationId", reservationId));
            assertFalse(again.isSuccess());
            assertEquals("CONFLICT", again.getCode());
            assertEquals(95, TestDatabase.creditScore(fx.studentId()));
        }
    }

    @Test
    @DisplayName("IT-SOCK-05 5 个 Socket 客户端并发抢同一时段：仅 1 个成功，其余冲突")
    void concurrentSocketClients() throws Exception {
        int clients = 5;
        List<String> usernames = new ArrayList<>();
        for (int i = 0; i < clients; i++) {
            String username = "sock_conc_" + i;
            TestDatabase.insertUser(username, "STUDENT", 100);
            usernames.add(username);
        }
        Map<String, Object> payload = new LinkedHashMap<>();
        payload.put("equipmentId", fx.fixedEquipmentId());
        payload.put("start", tomorrow(10));
        payload.put("end", tomorrow(11));

        ExecutorService pool = Executors.newFixedThreadPool(clients);
        CountDownLatch ready = new CountDownLatch(clients);
        CountDownLatch gate = new CountDownLatch(1);
        List<Future<String>> futures = new ArrayList<>();
        for (int i = 0; i < clients; i++) {
            final String username = usernames.get(i);
            futures.add(pool.submit(() -> {
                try (ServerConnection conn = new ServerConnection("127.0.0.1", port)) {
                    Response login = conn.send("LOGIN", null, Map.of("username", username, "password", "123456"));
                    String token = String.valueOf(asMap(login.getData()).get("token"));
                    ready.countDown();
                    gate.await();
                    Response response = conn.send("RESERVE", token, payload);
                    return response.isSuccess() ? "OK" : response.getCode();
                }
            }));
        }
        assertTrue(ready.await(10, TimeUnit.SECONDS));
        gate.countDown();
        List<String> results = new ArrayList<>();
        for (Future<String> future : futures) {
            results.add(future.get(30, TimeUnit.SECONDS));
        }
        pool.shutdownNow();
        long ok = results.stream().filter("OK"::equals).count();
        long conflict = results.stream().filter("CONFLICT"::equals).count();
        assertEquals(1, ok, "结果=" + results);
        assertEquals(4, conflict, "结果=" + results);
        assertEquals(1, TestDatabase.count("SELECT COUNT(*) FROM reservation WHERE status = 'RESERVED'"));
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> asMap(Object value) {
        return value instanceof Map<?, ?> map ? (Map<String, Object>) map : Map.of();
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> asList(Object value) {
        if (value instanceof List<?> list) {
            List<Map<String, Object>> result = new ArrayList<>();
            for (Object item : list) {
                result.add((Map<String, Object>) item);
            }
            return result;
        }
        return List.of();
    }

    private static long num(Object value) {
        return value instanceof Number number ? number.longValue() : Long.parseLong(String.valueOf(value));
    }
}
