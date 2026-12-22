package edu.cjsy.labres.dao;

import edu.cjsy.labres.domain.CreditLog;
import java.sql.SQLException;
import java.util.List;

/** 信用流水数据访问接口。 */
public interface CreditLogDao {

    long insert(CreditLog log) throws SQLException;

    List<CreditLog> findByUser(long userId) throws SQLException;
}
