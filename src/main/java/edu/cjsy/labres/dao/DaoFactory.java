package edu.cjsy.labres.dao;

import edu.cjsy.labres.dao.impl.JdbcCreditLogDao;
import edu.cjsy.labres.dao.impl.JdbcEquipmentDao;
import edu.cjsy.labres.dao.impl.JdbcLabDao;
import edu.cjsy.labres.dao.impl.JdbcMaintenanceDao;
import edu.cjsy.labres.dao.impl.JdbcReservationDao;
import edu.cjsy.labres.dao.impl.JdbcUserDao;
import java.sql.Connection;

/** DAO 工厂：绑定同一事务连接，供业务层在一个事务内获取各表 DAO。 */
public class DaoFactory {

    private final UserDao userDao;
    private final LabDao labDao;
    private final EquipmentDao equipmentDao;
    private final ReservationDao reservationDao;
    private final MaintenanceDao maintenanceDao;
    private final CreditLogDao creditLogDao;

    public DaoFactory(Connection connection) {
        this.userDao = new JdbcUserDao(connection);
        this.labDao = new JdbcLabDao(connection);
        this.equipmentDao = new JdbcEquipmentDao(connection);
        this.reservationDao = new JdbcReservationDao(connection);
        this.maintenanceDao = new JdbcMaintenanceDao(connection);
        this.creditLogDao = new JdbcCreditLogDao(connection);
    }

    public UserDao userDao() {
        return userDao;
    }

    public LabDao labDao() {
        return labDao;
    }

    public EquipmentDao equipmentDao() {
        return equipmentDao;
    }

    public ReservationDao reservationDao() {
        return reservationDao;
    }

    public MaintenanceDao maintenanceDao() {
        return maintenanceDao;
    }

    public CreditLogDao creditLogDao() {
        return creditLogDao;
    }
}
