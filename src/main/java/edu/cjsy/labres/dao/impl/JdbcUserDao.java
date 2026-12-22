package edu.cjsy.labres.dao.impl;

import edu.cjsy.labres.dao.UserDao;
import edu.cjsy.labres.domain.Role;
import edu.cjsy.labres.domain.User;
import edu.cjsy.labres.domain.UserFactory;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/** 基于 JDBC 的用户 DAO。 */
public class JdbcUserDao implements UserDao {

    private static final String COLUMNS =
            "user_id, username, password_hash, real_name, department, role, credit_score";

    private final Connection connection;

    public JdbcUserDao(Connection connection) {
        this.connection = connection;
    }

    @Override
    public Optional<User> findByUsername(String username) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM sys_user WHERE username = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setString(1, username);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public Optional<User> findById(long id) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM sys_user WHERE user_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public Optional<User> lockById(long id) throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM sys_user WHERE user_id = ? FOR UPDATE";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? Optional.of(map(rs)) : Optional.empty();
            }
        }
    }

    @Override
    public List<User> findAll() throws SQLException {
        String sql = "SELECT " + COLUMNS + " FROM sys_user ORDER BY user_id";
        List<User> users = new ArrayList<>();
        try (PreparedStatement ps = connection.prepareStatement(sql); ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                users.add(map(rs));
            }
        }
        return users;
    }

    @Override
    public long insert(User user, String passwordHash) throws SQLException {
        String sql = "INSERT INTO sys_user (username, password_hash, real_name, department, role, credit_score) "
                + "VALUES (?, ?, ?, ?, ?, ?)";
        try (PreparedStatement ps = connection.prepareStatement(sql, Statement.RETURN_GENERATED_KEYS)) {
            ps.setString(1, user.getUsername());
            ps.setString(2, passwordHash);
            ps.setString(3, user.getRealName());
            ps.setString(4, user.getDepartment());
            ps.setString(5, user.role().name());
            ps.setInt(6, user.getCreditScore());
            ps.executeUpdate();
            try (ResultSet keys = ps.getGeneratedKeys()) {
                if (keys.next()) {
                    return keys.getLong(1);
                }
            }
        }
        throw new SQLException("新增用户后未获取到主键");
    }

    @Override
    public void updateCreditScore(long userId, int creditScore) throws SQLException {
        String sql = "UPDATE sys_user SET credit_score = ? WHERE user_id = ?";
        try (PreparedStatement ps = connection.prepareStatement(sql)) {
            ps.setInt(1, creditScore);
            ps.setLong(2, userId);
            ps.executeUpdate();
        }
    }

    private User map(ResultSet rs) throws SQLException {
        return UserFactory.restore(
                rs.getLong("user_id"),
                rs.getString("username"),
                rs.getString("password_hash"),
                rs.getString("real_name"),
                rs.getString("department"),
                Role.valueOf(rs.getString("role")),
                rs.getInt("credit_score"));
    }
}
