package edu.cjsy.labres.dao.impl;

import edu.cjsy.labres.dao.EquipmentDao;
import edu.cjsy.labres.domain.Equipment;
import edu.cjsy.labres.domain.EquipmentFactory;
import edu.cjsy.labres.domain.EquipmentStatus;
import edu.cjsy.labres.domain.EquipmentType;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 基于 JDBC 的设备 DAO，查询时联表带出实验室名称并按类型多态还原实体。 */
public class JdbcEquipmentDao implements EquipmentDao {

    private static final String JOIN_SELECT = "SELECT e.equipment_id, e.asset_code, e.name, e.category, "
            + "e.equipment_type, e.lab_id, e.status, l.name AS lab_name "
            + "FROM equipment e JOIN lab l ON e.lab_id = l.lab_id";

    private static final String RAW_COLUMNS =
            "equipment_id, asset_code, name, category, equipment_type, lab_id, status";

    private final Connection connection;

    public JdbcEquipmentDao(Connection connection) {
        this.connection = connection;
    }

    @Override
    public Optional<Equipment> findById(long id) throws SQLException {
        String sql = JOIN_SELECT + " WHERE e.equipment_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapJoined(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public Optional<Equipment> lockById(long id) throws SQLException {
        String sql = "SELECT " + RAW_COLUMNS + " FROM equipment WHERE equipment_id = ? FOR UPDATE";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRaw(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public Optional<Equipment> findByAssetCode(String assetCode) throws SQLException {
        String sql = JOIN_SELECT + " WHERE e.asset_code = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, assetCode);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapJoined(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Equipment> search(Long labId, EquipmentType type, EquipmentStatus status) throws SQLException {
        StringBuilder sql = new StringBuilder(JOIN_SELECT).append(" WHERE 1 = 1");
        List<Object> params = new ArrayList<>();
        if (labId != null) {
            sql.append(" AND e.lab_id = ?");
            params.add(labId);
        }
        if (type != null) {
            sql.append(" AND e.equipment_type = ?");
            params.add(type.name());
        }
        if (status != null) {
            sql.append(" AND e.status = ?");
            params.add(status.name());
        }
        sql.append(" ORDER BY e.equipment_id");
        List<Equipment> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            for (int i = 0; i < params.size(); i++) {
                ps.setObject(i + 1, params.get(i));
            }
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapJoined(rs));
                }
            }
        }
        return result;
    }

    @Override
    public long insert(Equipment equipment) throws SQLException {
        String sql = "INSERT INTO equipment (asset_code, name, category, equipment_type, lab_id, status) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, equipment.getAssetCode());
            ps.setString(2, equipment.getName());
            ps.setString(3, equipment.getCategory());
            ps.setString(4, equipment.type().name());
            ps.setLong(5, equipment.getLabId());
            ps.setString(6, equipment.getStatus().name());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("新增设备后未获取到主键");
    }

    @Override
    public void update(Equipment equipment) throws SQLException {
        String sql = "UPDATE equipment SET name = ?, category = ?, equipment_type = ?, lab_id = ?, status = ? "
                + "WHERE equipment_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, equipment.getName());
            ps.setString(2, equipment.getCategory());
            ps.setString(3, equipment.type().name());
            ps.setLong(4, equipment.getLabId());
            ps.setString(5, equipment.getStatus().name());
            ps.setLong(6, equipment.getId());
            ps.executeUpdate();
        }
    }

    @Override
    public void updateStatus(long equipmentId, EquipmentStatus status) throws SQLException {
        String sql = "UPDATE equipment SET status = ? WHERE equipment_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, status.name());
            ps.setLong(2, equipmentId);
            ps.executeUpdate();
        }
    }

    private Equipment mapJoined(ResultSet rs) throws SQLException {
        Equipment equipment = mapRaw(rs);
        equipment.fillLabName(rs.getString("lab_name"));
        return equipment;
    }

    private Equipment mapRaw(ResultSet rs) throws SQLException {
        return EquipmentFactory.restore(
                rs.getLong("equipment_id"),
                rs.getString("asset_code"),
                rs.getString("name"),
                rs.getString("category"),
                EquipmentType.valueOf(rs.getString("equipment_type")),
                rs.getLong("lab_id"),
                EquipmentStatus.valueOf(rs.getString("status")));
    }
}
