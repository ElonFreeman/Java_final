package edu.cjsy.labres.dao;

import edu.cjsy.labres.domain.User;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** 用户数据访问接口。 */
public interface UserDao {

    Optional<User> findByUsername(String username) throws SQLException;

    Optional<User> findById(long id) throws SQLException;

    /** 在当前事务中锁定用户行（SELECT ... FOR UPDATE），保证信用分并发更新不丢失。 */
    Optional<User> lockById(long id) throws SQLException;

    List<User> findAll() throws SQLException;

    long insert(User user, String passwordHash) throws SQLException;

    void updateCreditScore(long userId, int creditScore) throws SQLException;
}
