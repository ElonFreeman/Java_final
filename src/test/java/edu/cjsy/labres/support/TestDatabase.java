package edu.cjsy.labres.support;

import edu.cjsy.labres.dao.DBUtil;
import edu.cjsy.labres.util.PasswordUtil;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/**
 * 集成测试数据库辅助类：测试使用独立的 labres_test 库（见 test/resources/db.properties），
 * 每个用例前调用 {@link #resetSchema()} 重建表结构，保证测试互不影响。
 */
public final class TestDatabase {

    /** 测试账号统一使用的口令哈希（明文 123456）。 */
    public static final String PASSWORD_HASH = PasswordUtil.hash("123456");

    @FunctionalInterface
    public interface RowMapper<T> {
        T map(ResultSet rs) throws SQLException;
    }

    private TestDatabase() {
    }

    public static void resetSchema() {
        Path schema = Path.of("sql", "schema.sql");
        try {
            String content = Files.readString(schema, StandardCharsets.UTF_8);
            content = content.replaceAll("(?m)--.*$", "");
            List<String> statements = new ArrayList<>();
            for (String part : content.split(";")) {
                String sql = part.trim();
                if (!sql.isEmpty()) {
                    statements.add(sql);
                }
            }
            try (Connection connection = DBUtil.getConnection(); Statement statement = connection.createStatement()) {
                for (String sql : statements) {
                    statement.execute(sql);
                }
            }
        } catch (IOException | SQLException e) {
            throw new IllegalStateException("初始化测试数据库失败：" + e.getMessage(), e);
        }
    }

    public static void execute(String sql, Object... params) {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            bind(ps, params);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new IllegalStateException("执行 SQL 失败：" + sql, e);
        }
    }

    public static long insert(String sql, Object... params) {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            bind(ps, params);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
            throw new IllegalStateException("未返回自增主键：" + sql);
        } catch (SQLException e) {
            throw new IllegalStateException("执行插入失败：" + sql, e);
        }
    }

    public static <T> T queryOne(String sql, RowMapper<T> mapper, Object... params) {
        try (Connection connection = DBUtil.getConnection();
             PreparedStatement ps = connection.prepareStatement(sql)) {
            bind(ps, params);
            try (ResultSet rs = ps.executeQuery()) {
                return mapper.map(rs);
            }
        } catch (SQLException e) {
            throw new IllegalStateException("执行查询失败：" + sql, e);
        }
    }

    public static long insertUser(String username, String role, int creditScore) {
        return insert("INSERT INTO sys_user (username, password_hash, real_name, department, role, credit_score) "
                        + "VALUES (?, ?, ?, ?, ?, ?)",
                username, PASSWORD_HASH, "测试" + username, "测试学院", role, creditScore);
    }

    public static long insertLab(String name, String building, String roomNo, String open, String close) {
        return insert("INSERT INTO lab (name, building, room_no, open_time, close_time) VALUES (?, ?, ?, ?, ?)",
                name, building, roomNo, java.sql.Time.valueOf(open + ":00"), java.sql.Time.valueOf(close + ":00"));
    }

    public static long insertEquipment(String assetCode, String name, String category, String type,
                                       long labId, String status) {
        return insert("INSERT INTO equipment (asset_code, name, category, equipment_type, lab_id, status) "
                + "VALUES (?, ?, ?, ?, ?, ?)", assetCode, name, category, type, labId, status);
    }

    public static long insertReservation(long userId, long equipmentId, LocalDateTime start, LocalDateTime end,
                                         String status, LocalDateTime checkedInAt, LocalDateTime returnedAt) {
        return insert("INSERT INTO reservation (user_id, equipment_id, start_time, end_time, status, "
                        + "checked_in_at, returned_at, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
                userId, equipmentId, start, end, status, checkedInAt, returnedAt, LocalDateTime.now());
    }

    public static long insertMaintenance(long equipmentId, long adminId, LocalDateTime start,
                                         LocalDateTime end, String reason) {
        return insert("INSERT INTO maintenance_record (equipment_id, admin_id, start_time, end_time, reason) "
                + "VALUES (?, ?, ?, ?, ?)", equipmentId, adminId, start, end, reason);
    }

    public static long count(String sql, Object... params) {
        Long value = queryOne(sql, rs -> rs.next() ? rs.getLong(1) : 0L, params);
        return value == null ? 0L : value;
    }

    public static int creditScore(long userId) {
        Integer score = queryOne("SELECT credit_score FROM sys_user WHERE user_id = ?",
                rs -> rs.next() ? rs.getInt(1) : null, userId);
        return score == null ? -1 : score;
    }

    public static String reservationStatus(long reservationId) {
        return queryOne("SELECT status FROM reservation WHERE reservation_id = ?",
                rs -> rs.next() ? rs.getString(1) : null, reservationId);
    }

    private static void bind(PreparedStatement ps, Object... params) throws SQLException {
        for (int i = 0; i < params.length; i++) {
            Object p = params[i];
            int index = i + 1;
            if (p == null) {
                ps.setNull(index, Types.NULL);
            } else if (p instanceof LocalDateTime time) {
                ps.setTimestamp(index, Timestamp.valueOf(time));
            } else {
                ps.setObject(index, p);
            }
        }
    }
}
