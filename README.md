# 实验室设备预约与管理系统（Java 程序设计综合课程设计）

基于 **Java 17 + Swing 无关的命令行客户端 + TCP Socket 服务端 + JDBC + MySQL** 的三层架构课程设计项目。系统面向高校实验室，支持学生、教师、管理员三种角色完成设备查询、时段预约、签到、归还、逾期扣分、设备维护登记与信用管理等业务，重点体现面向对象继承与多态、接口与策略模式、JDBC 事务、多线程并发控制与网络编程。

- 专业班级：25 级计算机科学与技术 1 班
- 姓名 / 学号：张浩 / 250223101156
- 指导教师：陈艺
- 完成日期：2026.12.25
- 项目名称：实验室设备预约与管理系统

---

## 1. 功能清单

| 编号 | 功能 | 说明 |
|---|---|---|
| F01 | 登录与角色权限 | 学生 / 教师 / 管理员登录；PBKDF2WithHmacSHA256 加盐存储口令；Session Token 鉴权 |
| F02 | 实验室与设备查询 | 按实验室、设备类型、状态筛选；查看设备已被占用的时段与维护时段 |
| F03 | 提交预约 | 30 分钟对齐、开放时段内、不早于当前时间、时长/提前天数/信用分/有效预约数校验、维护与预约冲突检测；并发安全 |
| F04 | 取消预约 | 仅本人未开始的 `RESERVED` 预约可取消，取消后释放时段 |
| F05 | 预约查询 | 学生/教师查看“我的预约”，管理员查看全部预约 |
| F06 | 签到与归还 | 开始后 15 分钟内签到；归还时计算逾期分钟数并结算扣分 |
| F07 | 信用与处罚 | 初始 100 分；未签到 -10；逾期按设备费率每小时扣分（单次封顶 20）；低于 60 分暂停预约；管理员可调整并写流水 |
| F08 | 设备与维护管理 | 管理员新增/修改/启停用设备，登记维护时段（与有效预约/已有维护冲突时拒绝） |

**角色预约配额**

| 角色 | 单次最长 | 同时有效预约 | 最多提前天数 | 最低信用分 |
|---|---|---|---|---|
| 学生 | 4 小时 | 2 个 | 3 天 | 60 |
| 教师 | 8 小时 | 4 个 | 7 天 | 60 |
| 管理员 | 12 小时 | 10 个 | 30 天 | 0 |

**设备类型与多态行为**

| 子类 | 类型 | 单次最长 | 逾期费率 | 说明 |
|---|---|---|---|---|
| `FixedEquipment` | FIXED 固定设备 | 8 小时 | 2 分/小时 | 须在实验室内使用 |
| `PortableEquipment` | PORTABLE 便携设备 | 12 小时 | 5 分/小时 | 可带出实验室，须按期归还 |

---

## 2. 技术栈与环境

| 项目 | 版本 / 说明 |
|---|---|
| JDK | 17 及以上（本机使用 OpenJDK 25 运行时与 JDK 27 编译，编译目标 release 17） |
| 构建工具 | Apache Maven 3.9+ |
| 数据库 | MySQL 8.0+（本机使用 Docker 容器 `java-JDBC`，端口 3306，库 `labres` / `labres_test`） |
| JDBC 驱动 | `com.mysql:mysql-connector-j:26.10.0` |
| JSON | `com.google.code.gson:gson:2.15.0` |
| 单元测试 | JUnit Jupiter 5.14.5 |
| 网络与并发 | 原生 TCP Socket、`ExecutorService`、`ScheduledExecutorService`、`ReentrantLock`、`ConcurrentHashMap` |

> 说明：本机默认的 `java` 是 OpenJDK 25 的 JRE（不含 javac），且 `mvn` 未加入 PATH。项目根目录提供了包装脚本 `./mvnw`，它会固定使用 `/usr/lib/jvm/java-27` 并调用本机已解压的 Maven 3.9.9；换机器时可用 `LABRES_JAVA_HOME` / `LABRES_MAVEN_HOME` 覆盖，或直接改用系统 `mvn`。

---

## 3. 项目结构

```text
final_proj
├── pom.xml                         # Maven 配置（编译、Surefire、Shade 打包）
├── mvnw                            # Maven 包装脚本（固定 JDK 27 + 本机 Maven 3.9.9）
├── .vscode/                        # VS Code 配置（JDK、Maven 导入路径、运行配置）
├── README.md                       # 本文件
├── sql/
│   ├── init.sql                    # 建库、建应用账号、导入表结构与样例数据
│   ├── schema.sql                  # 表结构（供初始化脚本与集成测试复用）
│   └── sample_data.sql             # 虚构样例数据（账号、实验室、设备、预约等）
├── scripts/
│   ├── init-db.sh                  # 初始化 MySQL
│   ├── run-server.sh               # 启动服务端
│   └── run-client.sh               # 启动命令行客户端
├── src/main/java/edu/cjsy/labres/
│   ├── config/AppContext.java      # 依赖装配上下文
│   ├── domain/                     # 实体、枚举、继承体系、工厂（User/Student/Teacher/Admin、Equipment/...）
│   ├── exception/                  # 业务异常层次
│   ├── util/                       # PasswordUtil、TimeUtil、AppConfig
│   ├── dao/                        # DAO 接口、DaoFactory、DBUtil、TransactionManager
│   │   └── impl/                   # Jdbc*DaoImpl
│   ├── service/                    # 业务接口、DTO
│   │   ├── impl/                   # 业务实现（含锁、事务、并发控制）
│   │   ├── policy/                 # ReservationPolicy、PenaltyPolicy 及默认实现
│   │   ├── notify/                 # NotificationSender 及实现
│   │   └── support/                # EquipmentLockManager
│   ├── protocol/                   # Request / Response / JsonUtil（行分隔 JSON 协议）
│   ├── server/                     # LabServer、ClientHandler、RequestRouter、SessionManager、ServerMain
│   └── client/                     # ClientMain、ConsoleClient、ServerConnection
├── src/main/resources/             # app.properties、db.properties
├── src/test/java/edu/cjsy/labres/  # 12 个测试类（30 单元 + 29 集成，共 59 个用例）
├── src/test/resources/db.properties# 测试库指向 labres_test
└── docs/
    ├── diagrams/                   # PlantUML 源码与 7 张 PNG（架构/ER/类图/流程/时序）
    ├── screenshots/                # 真实运行输出渲染的终端截图
    ├── evidence/                   # 演示记录与测试日志
    └── dev-log.md                  # 缺陷与排查记录（真实过程）
```

项目根目录的 `deliverables/` 保存按课程设计任务链整理的六份阶段交付文档：

| 文档 | 对应环节 | 主要内容 |
|---|---|---|
| `01_架构设计说明书.docx` | 架构设计 | 分层架构、模块划分、面向对象设计、关键流程、协议与并发 |
| `02_数据库实现说明书.docx` | 数据库实现 | E-R 图、六张表结构与约束、初始化脚本、JDBC 事务与验证 |
| `03_核心代码说明书.docx` | 核心代码 | 领域模型、策略、业务服务、DAO、Socket 服务端与客户端关键代码 |
| `04_单元测试报告.docx` | 单元测试 | 30 个单元测试 + 29 个集成测试、执行结果与缺陷记录 |
| `05_代码规范与质量报告.docx` | 规范代码 | 命名、格式、注释、异常、资源管理、安全编码与自检表 |
| `06_最终文档_实验室设备预约与管理系统.docx` | 最终文档 | 完整课程设计报告（45 页，含 7 张设计图与全部表格） |

如果提交平台只接收 `.java` 源文件而不支持压缩包：

- `deliverables/oop_java/`：面向对象核心业务源码 43 个 `.java` 文件（多文件上传时全选）；
- `deliverables/oop_single_file/LabReservationOopCore.java`：单文件备选版，合并领域模型、策略、异常与工具类，可直接编译运行；
- 具体说明见 `deliverables/面向对象设计与实现_提交说明.md`。

---

## 4. 快速开始

### 4.1 准备数据库

确保 Docker 容器 `java-JDBC` 正在运行且 3306 端口可用：

```bash
docker ps | grep java-JDBC
# 初始化 labres / labres_test、应用账号 labres/labres123 与样例数据
./scripts/init-db.sh
# 若 root 密码不是 123456 或端口不同，可用环境变量覆盖：
# MYSQL_HOST=127.0.0.1 MYSQL_PORT=3306 MYSQL_ROOT_USER=root MYSQL_ROOT_PASSWORD=123456 ./scripts/init-db.sh
```

### 4.2 运行测试

```bash
./mvnw clean test
# 全量 59 个用例：30 个单元测试 + 29 个集成测试（自动重建 labres_test 中的表）
```

### 4.3 打包与启动

```bash
./mvnw clean package
# 终端 1：启动服务端（默认端口 9527，可传参修改或设置环境变量 LABRES_SERVER_PORT）
./scripts/run-server.sh
# 终端 2：启动命令行客户端
./scripts/run-client.sh
```

> 客户端操作小技巧：主菜单中输入 `h` 可重新显示菜单；任何子功能输入到一半想放弃时，输入 `q` 并回车（编号步骤也可输入 `0` 或直接回车）即可取消当前操作返回主菜单，不需要按 `Ctrl+C`。
>
> 也可以不打包，直接用已生成的 JAR 启动：`java -cp target/lab-reservation.jar edu.cjsy.labres.server.ServerMain 9527` 与 `java -cp target/lab-reservation.jar edu.cjsy.labres.client.ClientMain 127.0.0.1 9527`。

### 4.4 在 VS Code 中运行（可选）

`.vscode/settings.json` 已配置好 JDK 27、Maven 包装脚本 `./mvnw` 与 JavaSE-17 运行时，`.vscode/launch.json` 中预置了两个运行配置：

1. 用 VS Code 打开项目根目录，等待右下角 Java 语言服务完成 Maven 导入（状态栏出现 `lab-reservation` 项目；若之前打开过且显示编译错误，按 `Ctrl+Shift+P` 执行 **Java: Clean Java Language Server Workspace** 后重启窗口）。
2. 在“运行和调试”面板选择 **ServerMain（启动服务端，端口 9527）** 启动服务端。
3. 再选择 **ClientMain（启动命令行客户端）** 启动客户端，按提示登录操作。

> 之前出现 `Unresolved compilation problems: AppConfig cannot be resolved` 的原因是：当时项目还没有 `pom.xml`、且 `mvn` 不在 PATH 中，Java 扩展退化成“无构建工具的隐式项目”，既没有引入 Gson / MySQL 驱动依赖，也用了不带 javac 的 JDK 25，导致源码只编译出一堆带错误的 stub。按上面的配置重新导入 Maven 项目后即可正常编译运行。

### 4.5 演示账号（样例数据，均为虚构）

| 用户名 | 口令 | 角色 | 说明 |
|---|---|---|---|
| `admin` | `admin123` | 管理员 | 设备/维护/用户/信用管理 |
| `teacher01` | `123456` | 教师 | 陈明，信用分 100 |
| `teacher02` | `123456` | 教师 | 王芳，信用分 95 |
| `student01` | `123456` | 学生 | 张浩，信用分 100 |
| `student02` | `123456` | 学生 | 李娜，信用分 90 |
| `student03` | `123456` | 学生 | 刘洋，信用分 55（低于门槛，不能预约） |

> 口令以 `pbkdf2$迭代次数$盐$派生密钥` 形式存储；交互式终端中密码输入不显示。使用管道/脚本非交互演示时，可设置 `LABRES_CLI_ECHO=true` 让客户端回显输入（口令显示为 `******`），便于生成可读的运行记录。

---

## 5. 业务规则摘要

1. **时间规则**：预约起止时间须以 30 分钟为单位（整点/半点）；必须在同一天且位于实验室开放时段内；开始时间不得早于当前时间；最多提前 N 天（按角色）。
2. **时长规则**：单次预约时长 ≤ `min(角色上限, 设备上限)`。
3. **冲突规则**：同一设备在 `RESERVED / IN_USE / OVERDUE` 状态下的时段不可重叠（端点相接视为不冲突）；维护时段内不可预约；已停用设备不可预约；登记维护时也不得与有效预约重叠。
4. **信用规则**：初始 100；未签到（超过开始后 15 分钟宽限期）扣 10；逾期归还按小时向上取整扣分（固定 2/小时，便携 5/小时，单次封顶 20）；信用分低于 60 不可预约；信用分下限为 0。
5. **状态机**：`RESERVED → IN_USE → COMPLETED`；`RESERVED → CANCELLED / NO_SHOW`；`IN_USE → OVERDUE → COMPLETED`。所有状态更新均为条件 UPDATE（CAS）+ 行锁，重复执行不会重复扣分。
6. **并发规则**：JVM 内按设备使用 `ReentrantLock` 串行化预约/维护登记；数据库事务内使用 `SELECT ... FOR UPDATE` 锁定用户行、设备行/预约行，并配合条件 UPDATE，保证不超约、不突破有效预约数上限、不重复扣分、不丢失信用分更新。

---

## 6. 通信协议

客户端与服务端基于 TCP 长连接通信，每行一个 UTF-8 JSON：

```json
// 请求
{"action":"RESERVE","token":"登录返回的令牌","data":{"equipmentId":1,"start":"2026-12-23 10:00","end":"2026-12-23 12:00"}}
// 成功响应
{"success":true,"code":"OK","message":"预约成功","data":{"id":4,"status":"RESERVED","equipmentName":"台式计算机", "...":"..."}}
// 失败响应
{"success":false,"code":"CONFLICT","message":"该时段已被预约，请选择其他时段"}
```

主要 `action`：`PING`、`LOGIN`、`LOGOUT`、`LIST_LABS`、`LIST_EQUIPMENT`、`LIST_SLOTS`、`RESERVE`、`CANCEL`、`CHECK_IN`、`RETURN`、`MY_RESERVATIONS`、`ALL_RESERVATIONS`、`ADMIN_ADD_EQUIPMENT`、`ADMIN_UPDATE_EQUIPMENT`、`ADMIN_SET_EQUIPMENT_STATUS`、`ADMIN_ADD_MAINTENANCE`、`ADMIN_LIST_MAINTENANCE`、`ADMIN_LIST_USERS`、`ADMIN_ADJUST_CREDIT`、`ADMIN_CREDIT_LOGS`。

错误码：`VALIDATION_ERROR`（参数/规则校验失败）、`CONFLICT`（状态冲突）、`NOT_FOUND`、`AUTH_FAILED`（登录失败/会话无效）、`FORBIDDEN`（权限不足）、`BAD_REQUEST`、`INTERNAL_ERROR`。

---

## 7. 测试与质量

- **单元测试（30 个）**：`PasswordUtilTest`、`TimeUtilTest`、`DomainModelTest`、`ReservationTest`、`DefaultReservationPolicyTest`、`DefaultPenaltyPolicyTest`，覆盖继承多态配额、状态迁移、边界与异常规则。
- **集成测试（29 个）**：`DaoIntegrationTest`（6）、`ReservationServiceIntegrationTest`（9）、`AdminServiceIntegrationTest`（3）、`SchedulerIntegrationTest`（2）、`ConcurrencyIntegrationTest`（4）、`SocketServerIntegrationTest`（5），覆盖真实 MySQL 的 CRUD/约束/事务回滚、服务业务、定时任务、并发抢约与归还、Socket 端到端。
- **真实缺陷记录**：见 `docs/dev-log.md`（D01–D04，包含复现、原因、修复与复测）。
- **测试日志与截图**：`docs/evidence/final-test-run.txt`、`docs/screenshots/screenshot_tests.png`。

---

## 8. 图表与报告材料

| 文件 | 说明 |
|---|---|
| `docs/diagrams/arch.png` | 系统总体架构图 |
| `docs/diagrams/er.png` | 数据库 E-R 图 |
| `docs/diagrams/class_domain.png` | 领域模型类图（继承/多态/实体行为） |
| `docs/diagrams/class_service.png` | 业务层与策略接口类图 |
| `docs/diagrams/class_dao.png` | 数据访问层类图 |
| `docs/diagrams/flow_reserve.png` | 提交预约核心业务流程图 |
| `docs/diagrams/sequence.png` | 预约—签到—归还时序图 |
| `docs/screenshots/screenshot_*.png` | 5 个真实运行场景截图 + 测试结果截图 |
| `docs/evidence/demo_*.txt` | 真实运行记录（原始文本） |

图表均由 `docs/diagrams/src/*.puml` 通过 PlantUML 根据实际代码结构生成。

---

## 9. 配置与安全说明

- `src/main/resources/db.properties` 中 `labres/labres123` 仅为本地课程演示账号（由 `sql/init.sql` 创建），非真实生产凭据；可通过环境变量 `LABRES_DB_URL`、`LABRES_DB_USER`、`LABRES_DB_PASSWORD` 覆盖。
- 口令采用 PBKDF2WithHmacSHA256（120000 次迭代、随机 16 字节盐、256 位密钥），哈希格式含迭代次数便于后续升级；校验失败不区分“用户不存在/密码错误”。
- 所有 SQL 使用 `PreparedStatement` 参数化，防止 SQL 注入。
- 密码、令牌等敏感信息不写入日志；示例数据均为虚构。

---

## 10. 已知限制与后续改进

- 预约限制在同一天内，不支持跨天预约与周期性预约。
- 暂时采用阻塞式 JDBC 连接（每次事务新建连接），后续可引入连接池（如 HikariCP）与连接复用。
- 会话保存在服务端内存，服务重启后需重新登录；后续可持久化或引入 JWT。
- 未实现“开始前提醒”推送、设备图片与统计报表；可作为后续扩展。
- 控制层采用命令行客户端，后续可在不改动业务层与协议层的前提下替换为 Swing/Web 前端。
