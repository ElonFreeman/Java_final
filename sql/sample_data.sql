-- =============================================================
-- 样例数据（全部为虚构演示数据，不含真实个人信息）
-- 演示账号：admin / admin123（管理员）
--           teacher01、teacher02 / 123456（教师）
--           student01、student02 / 123456（学生，student03 信用分 55 已受限）
-- 口令均使用 PBKDF2WithHmacSHA256 + 随机盐哈希存储，格式见 PasswordUtil
-- =============================================================
USE labres;

INSERT INTO sys_user (user_id, username, password_hash, real_name, department, role, credit_score) VALUES
(1, 'admin', 'pbkdf2$120000$j+9c65nodb0IqgAeVTSEww==$KRdZDfZge8kV5T1+S4CxA2FWgA/mEVmCalflX9hOH3w=', '系统管理员', '信息中心', 'ADMIN', 100),
(2, 'teacher01', 'pbkdf2$120000$5lGmsCA2MLlmNXmU5Ymegw==$o9UgjpMMz5pproZn8iIcJx1Z3vZ0XbGBRpuGCeyuEpM=', '陈明', '计算机科学与技术学院', 'TEACHER', 100),
(3, 'teacher02', 'pbkdf2$120000$nRLQondYw0rS0J7KvLTgcw==$YqAwJmXlhQ/dA8IWZ2XZ4mEMZZoNqC/LhI7k2ZwiWJQ=', '王芳', '大数据与智能工程学院', 'TEACHER', 95),
(4, 'student01', 'pbkdf2$120000$I9h02xtdGHKq0BIT134Jow==$KqhVOMfPXHjyWTPtw1eNv6BpoDk3/072DUfyCCqUj6I=', '张浩', '25级计算机科学与技术1班', 'STUDENT', 100),
(5, 'student02', 'pbkdf2$120000$d4kanA5Sp+LCWytqQJzDfQ==$z+37VjIm4DwEj5yIZOi0XuqL+D69Cr9zcRg6lGAjwNE=', '李娜', '25级计算机科学与技术1班', 'STUDENT', 90),
(6, 'student03', 'pbkdf2$120000$IanUtqE0l1E4OPOlU/nfvw==$66x8OdOJUiRZxpv2WU4adcRiI0ANSAQpszN3YFzeAMg=', '刘洋', '25级软件工程1班', 'STUDENT', 55);

INSERT INTO lab (lab_id, name, building, room_no, open_time, close_time) VALUES
(1, '计算机基础实验室', '实验楼A', 'A301', '08:00:00', '22:00:00'),
(2, '嵌入式系统实验室', '实验楼A', 'A405', '08:00:00', '21:00:00'),
(3, '智能硬件创新实验室', '实验楼B', 'B201', '09:00:00', '18:00:00');

INSERT INTO equipment (equipment_id, asset_code, name, category, equipment_type, lab_id, status) VALUES
(1, 'PC-A301-01', '台式计算机', '计算机', 'FIXED', 1, 'AVAILABLE'),
(2, 'OSC-A301-01', '数字示波器', '仪器仪表', 'FIXED', 1, 'AVAILABLE'),
(3, 'EQP-A405-01', '嵌入式开发板套件', '开发套件', 'PORTABLE', 2, 'AVAILABLE'),
(4, 'PRJ-A405-01', '便携投影仪', '多媒体设备', 'PORTABLE', 2, 'AVAILABLE'),
(5, 'WS-B201-01', '图形工作站笔记本', '计算机', 'PORTABLE', 3, 'AVAILABLE'),
(6, 'FPGA-A405-02', 'FPGA开发板', '开发套件', 'FIXED', 2, 'AVAILABLE'),
(7, 'RPI-B201-02', '树莓派套装', '开发套件', 'PORTABLE', 3, 'AVAILABLE'),
(8, 'DPR-B201-01', '3D打印机', '加工设备', 'FIXED', 3, 'RETIRED');

-- 明天的两笔有效预约与后天的维护时段（相对当前日期生成，便于随时演示）
INSERT INTO reservation (user_id, equipment_id, start_time, end_time, status, checked_in_at, returned_at, created_at) VALUES
(5, 2, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '09:00:00'),
       TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '11:00:00'), 'RESERVED', NULL, NULL, NOW()),
(2, 4, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '14:00:00'),
       TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 1 DAY), '16:00:00'), 'RESERVED', NULL, NULL, NOW()),
(4, 1, TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 1 DAY), '10:00:00'),
       TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 1 DAY), '12:00:00'), 'COMPLETED',
       TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 1 DAY), '10:00:00'),
       TIMESTAMP(DATE_SUB(CURDATE(), INTERVAL 1 DAY), '11:50:00'), NOW());

INSERT INTO maintenance_record (equipment_id, admin_id, start_time, end_time, reason, created_at) VALUES
(3, 1, TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 2 DAY), '14:00:00'),
      TIMESTAMP(DATE_ADD(CURDATE(), INTERVAL 2 DAY), '16:00:00'), '固件升级与接口检查', NOW());

INSERT INTO credit_log (user_id, reservation_id, delta, balance_after, reason, created_at) VALUES
(6, NULL, -45, 55, '历史逾期扣分结转（样例数据）', DATE_SUB(NOW(), INTERVAL 7 DAY));
