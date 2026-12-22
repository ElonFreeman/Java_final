-- =============================================================
-- 初始化脚本：创建数据库、应用账号，导入表结构与样例数据
-- 用法（在项目根目录执行，需 MySQL 管理员账号）：
--   mysql -h127.0.0.1 -P3306 -uroot -p < sql/init.sql
-- 注意：schema.sql / sample_data.sql 使用相对路径，请在项目根目录执行。
-- =============================================================
CREATE DATABASE IF NOT EXISTS labres DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE DATABASE IF NOT EXISTS labres_test DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

-- 应用专用账号（仅用于课程演示，非真实生产密码）
CREATE USER IF NOT EXISTS 'labres'@'%' IDENTIFIED BY 'labres123';
GRANT ALL PRIVILEGES ON labres.* TO 'labres'@'%';
GRANT ALL PRIVILEGES ON labres_test.* TO 'labres'@'%';
FLUSH PRIVILEGES;

USE labres;
SOURCE sql/schema.sql;
SOURCE sql/sample_data.sql;
