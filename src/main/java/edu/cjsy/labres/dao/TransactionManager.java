package edu.cjsy.labres.dao;

import edu.cjsy.labres.exception.DataAccessException;
import java.sql.Connection;
import java.sql.SQLException;

/**
 * 编程式事务模板：在同一个连接上执行一组 DAO 操作，正常提交、异常回滚。
 * 事务边界位于业务层，DAO 只关注单条 SQL。
 */
public class TransactionManager {

    @FunctionalInterface
    public interface SqlFunction<T> {
        T apply(Connection connection) throws SQLException;
    }

    public <T> T execute(SqlFunction<T> action) {
        try (Connection connection = DBUtil.getConnection()) {
            connection.setAutoCommit(false);
            try {
                T result = action.apply(connection);
                connection.commit();
                return result;
            } catch (SQLException | RuntimeException e) {
                rollbackQuietly(connection, e);
                throw e;
            }
        } catch (SQLException e) {
            throw new DataAccessException("数据库访问失败：" + e.getMessage(), e);
        }
    }

    private void rollbackQuietly(Connection connection, Exception origin) {
        try {
            connection.rollback();
        } catch (SQLException rollbackError) {
            origin.addSuppressed(rollbackError);
        }
    }
}
