package edu.cjsy.labres.dao;

import edu.cjsy.labres.domain.Lab;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;

/** 实验室数据访问接口。 */
public interface LabDao {

    Optional<Lab> findById(long id) throws SQLException;

    List<Lab> findAll() throws SQLException;

    long insert(Lab lab) throws SQLException;
}
