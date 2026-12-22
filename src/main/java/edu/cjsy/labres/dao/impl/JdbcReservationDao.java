package edu.cjsy.labres.dao.impl;

import edu.cjsy.labres.dao.ReservationDao;
import edu.cjsy.labres.domain.Reservation;
import edu.cjsy.labres.domain.ReservationStatus;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 基于 JDBC 的预约 DAO，状态变更均使用带条件的 UPDATE 保证幂等与并发安全。 */
public class JdbcReservationDao implements ReservationDao {

    private static final String JOIN_SELECT = "SELECT r.reservation_id, r.user_id, r.equipment_id, "
            + "r.start_time, r.end_time, r.status, r.checked_in_at, r.returned_at, r.created_at, "
            + "u.real_name AS user_name, e.name AS equipment_name, e.asset_code AS asset_code "
            + "FROM reservation r "
            + "JOIN sys_user u ON r.user_id = u.user_id "
            + "JOIN equipment e ON r.equipment_id = e.equipment_id";

    private static final String RAW_COLUMNS = "reservation_id, user_id, equipment_id, start_time, end_time, "
            + "status, checked_in_at, returned_at, created_at";

    private final Connection connection;

    public JdbcReservationDao(Connection connection) {
        this.connection = connection;
    }

    @Override
    public long insert(Reservation reservation) throws SQLException {
        String sql = "INSERT INTO reservation (user_id, equipment_id, start_time, end_time, status, "
                + "checked_in_at, returned_at, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)";
        LocalDateTime createdAt = reservation.getCreatedAt() == null ? LocalDateTime.now() : reservation.getCreatedAt();
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, reservation.getUserId());
            ps.setLong(2, reservation.getEquipmentId());
            ps.setObject(3, reservation.getStartTime());
            ps.setObject(4, reservation.getEndTime());
            ps.setString(5, reservation.getStatus().name());
            setNullableDateTime(ps, 6, reservation.getCheckedInAt());
            setNullableDateTime(ps, 7, reservation.getReturnedAt());
            ps.setObject(8, createdAt);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("新增预约后未获取到主键");
    }

    @Override
    public Optional<Reservation> findById(long id) throws SQLException {
        String sql = JOIN_SELECT + " WHERE r.reservation_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapJoined(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public Optional<Reservation> findByIdForUpdate(long id) throws SQLException {
        String sql = "SELECT " + RAW_COLUMNS + " FROM reservation WHERE reservation_id = ? FOR UPDATE";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(mapRaw(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<Reservation> findBlockingByEquipment(long equipmentId) throws SQLException {
        String sql = JOIN_SELECT + " WHERE r.equipment_id = ? "
                + "AND r.status IN ('RESERVED', 'IN_USE', 'OVERDUE') ORDER BY r.start_time";
        List<Reservation> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, equipmentId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapJoined(rs));
                }
            }
        }
        return result;
    }

    @Override
    public List<Reservation> findByUser(long userId, ReservationStatus status) throws SQLException {
        StringBuilder sql = new StringBuilder(JOIN_SELECT).append(" WHERE r.user_id = ?");
        if (status != null) {
            sql.append(" AND r.status = ?");
        }
        sql.append(" ORDER BY r.start_time DESC, r.reservation_id DESC");
        List<Reservation> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql.toString())) {
            ps.setLong(1, userId);
            if (status != null) {
                ps.setString(2, status.name());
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
    public List<Reservation> findAll() throws SQLException {
        String sql = JOIN_SELECT + " ORDER BY r.start_time DESC, r.reservation_id DESC";
        List<Reservation> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                result.add(mapJoined(rs));
            }
        }
        return result;
    }

    @Override
    public int countActiveByUser(long userId) throws SQLException {
        String sql = "SELECT COUNT(*) FROM reservation WHERE user_id = ? "
                + "AND status IN ('RESERVED', 'IN_USE', 'OVERDUE')";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                rs.next();
                return rs.getInt(1);
            }
        }
    }

    @Override
    public int updateStatus(long id, ReservationStatus expected, ReservationStatus target) throws SQLException {
        String sql = "UPDATE reservation SET status = ? WHERE reservation_id = ? AND status = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, target.name());
            ps.setLong(2, id);
            ps.setString(3, expected.name());
            return ps.executeUpdate();
        }
    }

    @Override
    public int checkIn(long id, LocalDateTime time) throws SQLException {
        String sql = "UPDATE reservation SET status = 'IN_USE', checked_in_at = ? "
                + "WHERE reservation_id = ? AND status = 'RESERVED'";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setObject(1, time);
            ps.setLong(2, id);
            return ps.executeUpdate();
        }
    }

    @Override
    public int finish(long id, LocalDateTime time) throws SQLException {
        String sql = "UPDATE reservation SET status = 'COMPLETED', returned_at = ? "
                + "WHERE reservation_id = ? AND status IN ('IN_USE', 'OVERDUE')";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setObject(1, time);
            ps.setLong(2, id);
            return ps.executeUpdate();
        }
    }

    @Override
    public List<Reservation> findNoShowCandidates(LocalDateTime threshold) throws SQLException {
        String sql = "SELECT " + RAW_COLUMNS + " FROM reservation "
                + "WHERE status = 'RESERVED' AND start_time < ? ORDER BY reservation_id";
        return queryRaw(sql, threshold);
    }

    @Override
    public List<Reservation> findOverdueCandidates(LocalDateTime now) throws SQLException {
        String sql = "SELECT " + RAW_COLUMNS + " FROM reservation "
                + "WHERE status = 'IN_USE' AND end_time < ? ORDER BY reservation_id";
        return queryRaw(sql, now);
    }

    private List<Reservation> queryRaw(String sql, LocalDateTime time) throws SQLException {
        List<Reservation> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setObject(1, time);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    result.add(mapRaw(rs));
                }
            }
        }
        return result;
    }

    private Reservation mapJoined(ResultSet rs) throws SQLException {
        Reservation reservation = mapRaw(rs);
        reservation.attachDisplayInfo(rs.getString("user_name"), rs.getString("equipment_name"),
                rs.getString("asset_code"));
        return reservation;
    }

    private Reservation mapRaw(ResultSet rs) throws SQLException {
        return new Reservation(
                rs.getLong("reservation_id"),
                rs.getLong("user_id"),
                rs.getLong("equipment_id"),
                rs.getObject("start_time", LocalDateTime.class),
                rs.getObject("end_time", LocalDateTime.class),
                ReservationStatus.valueOf(rs.getString("status")),
                rs.getObject("checked_in_at", LocalDateTime.class),
                rs.getObject("returned_at", LocalDateTime.class),
                rs.getObject("created_at", LocalDateTime.class));
    }

    private void setNullableDateTime(PreparedStatement ps, int index, LocalDateTime value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.TIMESTAMP);
        } else {
            ps.setObject(index, value);
        }
    }
}
