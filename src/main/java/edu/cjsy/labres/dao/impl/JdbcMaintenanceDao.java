package edu.cjsy.labres.dao.impl;

import edu.cjsy.labres.dao.MaintenanceDao;
import edu.cjsy.labres.domain.MaintenanceRecord;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 基于 JDBC 的设备维护记录 DAO。 */
public class JdbcMaintenanceDao implements MaintenanceDao {

    private static final String JOIN_SELECT = "SELECT m.maintenance_id, m.equipment_id, m.admin_id, "
            + "m.start_time, m.end_time, m.reason, m.created_at, "
            + "e.name AS equipment_name, u.real_name AS admin_name "
            + "FROM maintenance_record m "
            + "JOIN equipment e ON m.equipment_id = e.equipment_id "
            + "JOIN sys_user u ON m.admin_id = u.user_id";

    private final Connection connection;

    public JdbcMaintenanceDao(Connection connection) {
        this.connection = connection;
    }

    @Override
    public long insert(MaintenanceRecord record) throws SQLException {
        String sql = "INSERT INTO maintenance_record (equipment_id, admin_id, start_time, "
                + "end_time, reason, created_at) VALUES (?, ?, ?, ?, ?, ?)";
        LocalDateTime createdAt = record.getCreatedAt() == null ? LocalDateTime.now() : record.getCreatedAt();
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, record.getEquipmentId());
            ps.setLong(2, record.getAdminId());
            ps.setObject(3, record.getStartTime());
            ps.setObject(4, record.getEndTime());
            ps.setString(5, record.getReason());
            ps.setObject(6, createdAt);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("新增维护记录后未获取到主键");
    }

    @Override
    public Optional<MaintenanceRecord> findById(long id) throws SQLException {
        String sql = JOIN_SELECT + " WHERE m.maintenance_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<MaintenanceRecord> findByEquipment(long equipmentId) throws SQLException {
        String sql = JOIN_SELECT + " WHERE m.equipment_id = ? ORDER BY m.start_time";
        List<MaintenanceRecord> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, equipmentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(map(rs));
                }
            }
        }
        return result;
    }

    @Override
    public List<MaintenanceRecord> findAll() throws SQLException {
        String sql = JOIN_SELECT + " ORDER BY m.start_time DESC, m.maintenance_id DESC";
        List<MaintenanceRecord> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(map(rs));
            }
        }
        return result;
    }

    private MaintenanceRecord map(ResultSet rs) throws SQLException {
        MaintenanceRecord record = new MaintenanceRecord(
                rs.getLong("maintenance_id"),
                rs.getLong("equipment_id"),
                rs.getLong("admin_id"),
                rs.getObject("start_time", LocalDateTime.class),
                rs.getObject("end_time", LocalDateTime.class),
                rs.getString("reason"),
                rs.getObject("created_at", LocalDateTime.class));
        record.attachDisplayInfo(rs.getString("equipment_name"), rs.getString("admin_name"));
        return record;
    }
}
