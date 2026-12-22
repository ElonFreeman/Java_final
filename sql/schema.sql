-- =============================================================
-- 实验室设备预约与管理系统 数据库表结构（MySQL 8.0+ / MariaDB 10.6+）
-- 说明：本脚本仅包含表结构（含清理旧表），供初始化脚本与自动化测试复用。
-- =============================================================

DROP TABLE IF EXISTS credit_log;
DROP TABLE IF EXISTS maintenance_record;
DROP TABLE IF EXISTS reservation;
DROP TABLE IF EXISTS equipment;
DROP TABLE IF EXISTS lab;
DROP TABLE IF EXISTS sys_user;

-- 用户表：三种角色共用一张表，角色差异行为由 Java 继承体系实现
CREATE TABLE sys_user (
    user_id       BIGINT       NOT NULL AUTO_INCREMENT COMMENT '用户编号',
    username      VARCHAR(32)  NOT NULL COMMENT '登录名',
    password_hash VARCHAR(255) NOT NULL COMMENT 'PBKDF2 加盐哈希',
    real_name     VARCHAR(32)  NOT NULL COMMENT '真实姓名',
    department    VARCHAR(64)  NULL COMMENT '院系/部门',
    role          ENUM('STUDENT','TEACHER','ADMIN') NOT NULL COMMENT '角色',
    credit_score  INT          NOT NULL DEFAULT 100 COMMENT '信用分（0-100）',
    created_at    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (user_id),
    UNIQUE KEY uk_user_username (username),
    CONSTRAINT chk_user_credit CHECK (credit_score BETWEEN 0 AND 100)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '系统用户';

-- 实验室表
CREATE TABLE lab (
    lab_id     BIGINT      NOT NULL AUTO_INCREMENT COMMENT '实验室编号',
    name       VARCHAR(64) NOT NULL COMMENT '实验室名称',
    building   VARCHAR(64) NOT NULL COMMENT '楼栋',
    room_no    VARCHAR(16) NOT NULL COMMENT '房间号',
    open_time  TIME        NOT NULL COMMENT '开放开始时间',
    close_time TIME        NOT NULL COMMENT '开放结束时间',
    PRIMARY KEY (lab_id),
    UNIQUE KEY uk_lab_room (building, room_no),
    CONSTRAINT chk_lab_hours CHECK (open_time < close_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '实验室';

-- 设备表：FIXED 固定设备 / PORTABLE 便携设备 对应 Java 两个子类
CREATE TABLE equipment (
    equipment_id   BIGINT      NOT NULL AUTO_INCREMENT COMMENT '设备编号',
    asset_code     VARCHAR(32) NOT NULL COMMENT '资产编号',
    name           VARCHAR(64) NOT NULL COMMENT '设备名称',
    category       VARCHAR(32) NOT NULL COMMENT '设备类别',
    equipment_type ENUM('FIXED','PORTABLE') NOT NULL COMMENT '设备类型',
    lab_id         BIGINT      NOT NULL COMMENT '所属实验室',
    status         ENUM('AVAILABLE','RETIRED') NOT NULL DEFAULT 'AVAILABLE' COMMENT '状态',
    created_at     DATETIME    NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (equipment_id),
    UNIQUE KEY uk_equipment_asset (asset_code),
    KEY idx_equipment_lab (lab_id),
    CONSTRAINT fk_equipment_lab FOREIGN KEY (lab_id) REFERENCES lab (lab_id)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '设备';

-- 预约表
CREATE TABLE reservation (
    reservation_id BIGINT   NOT NULL AUTO_INCREMENT COMMENT '预约编号',
    user_id        BIGINT   NOT NULL COMMENT '预约人',
    equipment_id   BIGINT   NOT NULL COMMENT '设备',
    start_time     DATETIME NOT NULL COMMENT '开始时间',
    end_time       DATETIME NOT NULL COMMENT '结束时间',
    status         ENUM('RESERVED','IN_USE','OVERDUE','COMPLETED','CANCELLED','NO_SHOW')
                   NOT NULL DEFAULT 'RESERVED' COMMENT '状态',
    checked_in_at  DATETIME NULL COMMENT '签到时间',
    returned_at    DATETIME NULL COMMENT '归还时间',
    created_at     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (reservation_id),
    KEY idx_reservation_equipment_time (equipment_id, start_time, end_time),
    KEY idx_reservation_user (user_id),
    KEY idx_reservation_status (status),
    CONSTRAINT fk_reservation_user FOREIGN KEY (user_id) REFERENCES sys_user (user_id),
    CONSTRAINT fk_reservation_equipment FOREIGN KEY (equipment_id) REFERENCES equipment (equipment_id),
    CONSTRAINT chk_reservation_time CHECK (end_time > start_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '设备预约';

-- 维护记录表
CREATE TABLE maintenance_record (
    maintenance_id BIGINT       NOT NULL AUTO_INCREMENT COMMENT '维护编号',
    equipment_id   BIGINT       NOT NULL COMMENT '设备',
    admin_id       BIGINT       NOT NULL COMMENT '登记管理员',
    start_time     DATETIME     NOT NULL COMMENT '维护开始时间',
    end_time       DATETIME     NOT NULL COMMENT '维护结束时间',
    reason         VARCHAR(200) NOT NULL COMMENT '维护原因',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (maintenance_id),
    KEY idx_maintenance_equipment (equipment_id, start_time, end_time),
    CONSTRAINT fk_maintenance_equipment FOREIGN KEY (equipment_id) REFERENCES equipment (equipment_id),
    CONSTRAINT fk_maintenance_admin FOREIGN KEY (admin_id) REFERENCES sys_user (user_id),
    CONSTRAINT chk_maintenance_time CHECK (end_time > start_time)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '设备维护记录';

-- 信用流水表
CREATE TABLE credit_log (
    log_id         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '流水编号',
    user_id        BIGINT       NOT NULL COMMENT '用户',
    reservation_id BIGINT       NULL COMMENT '关联预约',
    delta          INT          NOT NULL COMMENT '本次变动值',
    balance_after  INT          NOT NULL COMMENT '变动后余额',
    reason         VARCHAR(200) NOT NULL COMMENT '变动原因',
    created_at     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    PRIMARY KEY (log_id),
    KEY idx_credit_user (user_id),
    CONSTRAINT fk_credit_user FOREIGN KEY (user_id) REFERENCES sys_user (user_id),
    CONSTRAINT fk_credit_reservation FOREIGN KEY (reservation_id) REFERENCES reservation (reservation_id),
    CONSTRAINT chk_credit_balance CHECK (balance_after BETWEEN 0 AND 100)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '信用分变动流水';
