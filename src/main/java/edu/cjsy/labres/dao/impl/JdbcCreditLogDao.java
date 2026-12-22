package edu.cjsy.labres.dao.impl;

import edu.cjsy.labres.dao.CreditLogDao;
import edu.cjsy.labres.domain.CreditLog;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.sql.Types;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

/** 基于 JDBC 的信用流水 DAO。 */
public class JdbcCreditLogDao implements CreditLogDao {

    private final Connection connection;

    public JdbcCreditLogDao(Connection connection) {
        this.connection = connection;
    }

    @Override
    public long insert(CreditLog log) throws SQLException {
        String sql = "INSERT INTO credit_log (user_id, reservation_id, delta, balance_after, reason, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        LocalDateTime createdAt = log.getCreatedAt() == null ? LocalDateTime.now() : log.getCreatedAt();
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setLong(1, log.getUserId());
            if (log.getReservationId() == null) {
                ps.setNull(2, Types.BIGINT);
            } else {
                ps.setLong(2, log.getReservationId());
            }
            ps.setInt(3, log.getDelta());
            ps.setInt(4, log.getBalanceAfter());
            ps.setString(5, log.getReason());
            ps.setObject(6, createdAt);
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("新增信用流水后未获取到主键");
    }

    @Override
    public List<CreditLog> findByUser(long userId) throws SQLException {
        String sql = "SELECT c.log_id, c.user_id, c.reservation_id, c.delta, c.balance_after, c.reason, "
                + "c.created_at, u.real_name AS user_name "
                + "FROM credit_log c JOIN sys_user u ON c.user_id = u.user_id "
                + "WHERE c.user_id = ? ORDER BY c.log_id DESC";
        List<CreditLog> result = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, userId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    long rawReservationId = rs.getLong("reservation_id");
                    Long reservationId = rs.wasNull() ? null : rawReservationId;
                    CreditLog log = new CreditLog(
                            rs.getLong("log_id"),
                            rs.getLong("user_id"),
                            reservationId,
                            rs.getInt("delta"),
                            rs.getInt("balance_after"),
                            rs.getString("reason"),
                            rs.getObject("created_at", LocalDateTime.class));
                    log.fillUserName(rs.getString("user_name"));
                    result.add(log);
                }
            }
        }
        return result;
    }
}
