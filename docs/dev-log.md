# 开发与缺陷排查记录（docs/dev-log.md）

本文件记录项目开发与测试过程中真实发现的问题、定位过程、修复措施与复测结果，用于报告第 6.3 节。
所有条目均来自实际开发过程；测试日志保存在 `docs/evidence/`。

| 编号 | 发现阶段 | 关联用例/证据 | 状态 |
|---|---|---|---|
| D01 | 编码与自检 | IT-DAO-05 | 已修复并复测通过 |
| D02 | 首次全量测试 | IT-CONC-04、`docs/evidence/before-fix-concurrency.txt` | 已修复并复测通过 |
| D03 | 测试偶发失败 | IT-SOCK-04 | 已修复并复测通过 |
| D04 | CLI 演示运行 | `docs/evidence/demo_student_reserve.txt` | 已修复并复测通过 |

---

## D01 CreditLogDao 可空外键判断顺序错误

- **现象（代码评审发现）**：`JdbcCreditLogDao.findByUser` 中 `reservation_id` 允许为 NULL（管理员调整信用分不关联预约），原代码先执行多个 `rs.getLong(...)`，随后才调用 `rs.wasNull()` 决定是否为 null。
- **原因**：JDBC 的 `ResultSet.wasNull()` 只对“最近一次读取的列”有效；参数求值先读取了 `log_id`、`user_id`，此时 `wasNull()` 检查的是 `user_id`，必然为 false，导致空外键被错误还原为 0。
- **修复**：先 `long raw = rs.getLong("reservation_id"); Long reservationId = rs.wasNull() ? null : raw;` 立即判断，再读取其他列。
- **复测**：`DaoIntegrationTest` IT-DAO-05 插入 `reservation_id = NULL` 的流水并断言还原为 `null`，测试通过。

## D02 并发预约突破“有效预约数上限”

- **现象**：首次执行全量测试（59 个用例）时 `ConcurrencyIntegrationTest.concurrentReservationsRespectActiveLimit` 失败，结果 5 个线程全部成功（期望学生最多 2 个有效预约）：
  `结果=[OK, OK, OK, OK, OK] ==> expected: <2> but was: <5>`（证据：`docs/evidence/before-fix-concurrency.txt`）。
- **定位与原因**：预约事务只按 `equipment_id` 执行 `SELECT ... FOR UPDATE` 锁定设备行；当同一用户并发预约 **不同设备** 时，5 个事务锁住不同行并行执行，各自的 `countActiveByUser` 都读到 0，随后都插入成功，导致有效预约数超过角色上限 2。
- **修复**：在 `ReservationServiceImpl.reserve` 的事务开始处改为调用 `UserDao.lockById`（`SELECT ... FOR UPDATE`）锁定用户行，再锁设备行；这样同一用户的并发预约在事务内串行，`countActiveByUser` 读取到最新已提交数量。锁顺序固定为“用户行 → 设备行”，归还/定时任务为“预约行 → 用户行”，不存在循环等待。
- **复测**：`IT-CONC-04` 通过（2 个成功、3 个 CONFLICT）；同时 `IT-CONC-01/02/03`、全量 59 个用例通过；另补充 `IT-CONC-03` 验证同一用户两笔逾期预约并发归还时两次扣分均生效（用户行锁保证信用分不丢失更新）。

## D03 Socket 集成测试偶发失败（时间精度）

- **现象**：`SocketServerIntegrationTest.returnOverdueViaSocket` 间歇性失败在断言 `overdueMinutes >= 50`（期望 true 实际 false），单独重跑时好时坏。
- **定位与原因**：测试用 `LocalDateTime.now()` 生成 `end_time = now - 50min`，其中带有纳秒；MySQL 的 `DATETIME` 列不保存小数秒，写入时会对未定义精度的小数秒四舍五入，`end_time` 可能被向上取整到下一秒，于是归还时 `Duration.toMinutes()` 得到 49 分钟。生产预约时间为 30 分钟对齐的整点/半点（秒与纳秒为 0），不受影响。
- **修复**：测试数据构造改为 `LocalDateTime.now().withNano(0)`，消除边界不确定性。
- **复测**：该用例连续多次运行通过，全量测试通过。

## D04 命令行客户端实验室编号显示为 `1.0`

- **现象**：首次真实 CLI 演示记录中出现 `1.0 | 计算机基础实验室 | ...`、`2.0 | 嵌入式系统实验室 ...`（首次捕获时观察到的输出）。
- **定位与原因**：响应经 Gson 反序列化为 `Map<String,Object>` 时，JSON 数字统一成为 `Double`；`ConsoleClient.showLabs()` 直接用 `String.valueOf` 输出 `id`，因此长整型编号显示为带小数点的 `1.0`。其他列表使用了 `num()` 转换，故未出现。
- **修复**：`showLabs()` 中编号改用 `num(lab.get("id"))` 按 long 输出。
- **复测**：重新捕获演示记录，编号显示为 `1 / 2 / 3`，其余学生/管理员流程输出正常。

---

## 测试代码自身问题的说明（非产品缺陷）

首次全量测试的 5 个失败中，除 D02 属于产品并发缺陷外，其余为测试代码自身问题，均已修正：
1. `PasswordUtilTest` 篡改哈希时修改的是 Base64 末尾填充位，解码后字节未变化；改为修改派生密钥内容首字符后校验失败，断言通过。
2. `DaoIntegrationTest` 中误写 `checkIn` 期望值为 0（实际应为对 RESERVED 的 finish 返回 0），修正断言。
3. `DaoIntegrationTest` 通过测试辅助类直接插入重复用户名时被包装为 `IllegalStateException`；改为通过 DAO 触发唯一约束并断言 `DataAccessException`。
4. `AdminServiceIntegrationTest` 期望流水条数漏算了一次 `-45` 调整，修正为 3 条（2 次调整 + 1 次扣至 55 分）。
