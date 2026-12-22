package edu.cjsy.labres.dao.impl;

import edu.cjsy.labres.dao.LabDao;
import edu.cjsy.labres.domain.Lab;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 基于 JDBC 的实验室 DAO。 */
public class JdbcLabDao implements LabDao {

    private static final String COLUMNS = "lab_id, name, building, room_no, open_time, close_time";

    private final Connection connection;

    public JdbcLabDao(Connection connection) {
        this.connection = connection;
    }

    @Override
    public Optional<Lab> findById(long id) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM lab WHERE lab_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Lab> findAll() throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM lab ORDER BY lab_id";
        List<Lab> labs = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                labs.add(map(rs));
            }
        }
        return labs;
    }

    @Override
    public long insert(Lab lab) throws SQLException {
        String sql = "INSERT INTO lab (name, building, room_no, open_time, close_time) VALUES (?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, lab.getName());
            ps.setString(2, lab.getBuilding());
            ps.setString(3, lab.getRoomNo());
            ps.setObject(4, lab.getOpenTime());
            ps.setObject(5, lab.getCloseTime());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("新增实验室后未获取到主键");
    }

    private Lab map(ResultSet rs) throws SQLException {
        return new Lab(
                rs.getLong("lab_id"),
                rs.getString("name"),
                rs.getString("building"),
                rs.getString("room_no"),
                rs.getObject("open_time", LocalTime.class),
                rs.getObject("close_time", LocalTime.class));
    }
}
