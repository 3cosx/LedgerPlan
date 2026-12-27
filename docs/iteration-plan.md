# LedgerPlan 版本迭代计划

> 本文记录多账本时期的方案。当前已改为每人一本账，流水查询直接在请求线程读取本人账本。现行接口和升级方式见[记账业务重构](accounting-refactor.md)。

围绕「多账本流水查询」的容量治理，按「先减量、再合流、后缓存」推进。
架构背景见 [架构评审](architecture-review.md)。

| 版本 | 目标 | 状态 | 说明 |
| --- | --- | --- | --- |
| v1.1 | 首屏只查默认账本 | 已完成 | 不传账本时只查默认账本；单账本查询不再走线程池 |
| v1.2 | 多账本合并为单 SQL | 待启动 | UNION ALL + 内存分组，去掉扇出线程池 |
| v1.3 | 账本首页缓存 | 规划中 | 方案 4 后半部分，Redis 缓存首屏结果 |

## 背景

`POST /transaction/listTransactionByLeger` 单次最多查询 20 个账本，原实现为每个账本提交一个线程池任务。
以 8 核环境为例：线程池 `core=8`、`max=16`、队列 100，Hikari 连接池 20。
一个 20 账本的请求最多占用 16 个线程和 16 条连接，两个并发请求即可打满连接池，
队列满后 `AbortPolicy` 直接返回「系统繁忙」。

## 迭代原则

- 先降低单请求的资源占用（v1.1、v1.2），再考虑缓存和扩容。
- 每一步都可独立上线、可回滚，不依赖数据库结构变更。
- 验收以首屏 P95、连接池使用率、线程池队列长度为指标。

## v1.1 首屏只查默认账本（已完成）

### 目标

首屏只取默认账本的首页流水，把单请求的查询扇出从最多 20 降到 1；
其它账本由前端在用户展开或切换时按需加载。

### 接口约定

`POST /transaction/listTransactionByLeger`

| `transactions` | 行为 |
| --- | --- |
| 空或 null | 返回 `[[默认账本流水]]`；用户没有账本时返回 `[]` |
| 1 项 | 在请求线程直接查询，不占用 `ledgerPlanTaskExecutor` |
| 2 ~ 20 项 | 保留并行查询，v1.2 再合并为单 SQL |
| 超过 20 项 | 400，提示单次最多 20 个账本 |

每项仍支持 `type`、`categoryId`、`payChannel`、`startTime`、`endTime`、
`lastTransactionTime` + `lastTransactionId` 复合游标、`size`（1~100，默认 20）。

前端约定：

- 首屏：`{ "transactions": [] }`。
- 默认账本翻页：传 `ledgerId` + 复合游标。
- 展开或切换其它账本时，再按 `ledgerId` 调用同一接口。

### 实现

- `LedgerService#getDefaultLedgerId`：按 `user_id + is_default = 1` 取默认账本主键。
- `LedgerAdapter#findDefaultLedgerId`：交易侧通过适配层访问，不直接依赖账本领域服务。
- `TransactionAggregateService#listTransactionByLeger`：
  - 空列表走 `listDefaultLedger`，只产生一次默认账本查询和一次流水查询；
  - 单账本跳过 `CompletableFuture` 和线程池；
  - 多账本逻辑保持不变。

### 验收

- 首屏请求线程池任务数为 0。
- 没有默认账本的账号返回空数组，不报错。
- 多账本请求的返回顺序与请求顺序一致。
- 单测覆盖：空列表、无账本、单账本、多账本顺序。

### 回滚

恢复「空账本返回 400」和单账本走线程池的旧逻辑即可，无数据结构变更。

## v1.2 多账本查询合并为单 SQL（待启动）

触发条件：多账本请求占比升高，或 Hikari 连接池使用率 / 「系统繁忙」错误持续上升。

### 目标

把 2~20 个账本的查询合并成一条 SQL：每请求 1 条连接、1 次数据库往返，
移除该链路的线程池扇出。

### 方案

每个账本一段带括号的 `SELECT` 分支，用 `UNION ALL` 拼接，**不套外层派生表**：

```sql
(SELECT t.id, t.ledger_id, l.ledger_name, ...
   FROM `transaction` t
   INNER JOIN ledger l ON l.id = t.ledger_id AND l.user_id = #{userId}
  WHERE t.is_deleted = 0 AND t.ledger_id = #{q0.ledgerId}
    /* 可选筛选、游标 */
  ORDER BY t.transaction_time DESC, t.id DESC
  LIMIT #{q0.size})
UNION ALL
(SELECT ... WHERE t.ledger_id = #{q1.ledgerId} ... ORDER BY ... LIMIT #{q1.size})
```

- MyBatis `<foreach collection="queries" separator=" UNION ALL ">` 拼接分支，参数全部使用 `#{}`。
- 不写 `SELECT * FROM (...) x`：每个分支独立走 `idx_tx_ledger_time` 取满 `size` 行后即停止，
  避免派生表物化和额外的外层排序。
- 分支之间的返回顺序不依赖；Java 侧按 `ledgerId` 分组，分支内顺序由各自的 `ORDER BY` 保证。
- 用 `<select timeout="3">` 替代 `CompletableFuture.orTimeout`。
- 保留 `INNER JOIN ledger ... user_id = #{userId}` 做归属校验。

### 为什么不用子查询 / 窗口函数

- MySQL 没有 `QUALIFY`，`ROW_NUMBER() OVER (PARTITION BY ledger_id ...)` 必须再套一层派生表过滤 `rn <= size`，
  本质仍是子查询，而且会扫描所选账本的全部命中行，数据量大时更慢。
- 去掉 UNION 和子查询、只用 `ledger_id IN (...)` 的单条查询只能做全局 `LIMIT`，
  不同账本的条数无法均衡（大账本会挤掉小账本），无法保持现有「每个账本各一页」的语义。
- MySQL 要求对 UNION 中单个分支使用 `ORDER BY/LIMIT` 时加括号，这只是查询表达式语法，不是子查询；
  服务端没有派生表，也不会额外物化。

### 取舍

- 各分支在 MySQL 内串行执行，单请求极限延迟可能略高于并行；
  但每段只取 `size` 行，通常是毫秒级，换来的是 1 条连接、1 次往返的确定性。
- SQL 变长（最多 20 段），需要单测覆盖动态 SQL 生成和内存分组。
- 返回结构已统一为 `[{ledgerId, items, hasMore}]`，本次改造只替换取数方式，响应结构不变。

### 验收

- 多账本请求只占用 1 条数据库连接。
- `EXPLAIN` 显示每个分支都命中 `idx_tx_ledger_time`，扫描行数接近 `size`。
- Java 分组后每组的 `items` 顺序与请求顺序一致，账本内按时间倒序；`hasMore` 按多取一条判定。
- 压测时并发用户数翻倍，连接池使用率线性增长而非被单请求占满。
- 超时场景返回统一错误，不残留未取消任务。

### 回滚

保留旧的并行实现，通过配置或代码开关切回；无数据库变更。

## v1.3 账本首页缓存（规划中）

方案 4 的后半部分。触发条件：v1.1 / v1.2 上线后首屏 QPS 仍高，或数据库读压力成为瓶颈。

### 方案

- Key：`ledger-plan:tx:first-page:{userId}:{ledgerId}:{filterHash}`。
- Value：首页 `List<TransactionDTO>`，TTL 30~60 秒。
- 失效：该账本流水创建 / 更新 / 删除、账本删除时删除对应 key；TTL 作为兜底。
- 仅缓存无游标的第一页；翻页和复杂筛选组合命中率低，不缓存。
- 读路径 cache-aside：先读缓存，未命中查库回填；Redis 异常时降级为直接查库。

### 一致性

- 允许 TTL 内的最终一致；写后立即失效即可满足当前场景。
- 多实例部署统一使用 Redis，不引入本地缓存。
- Redis 版本 3.2，不使用 `GETDEL`、`SET ... KEEPTTL` 等新命令。

### 验收

- 稳定态首屏缓存命中率 > 70%。
- 写入流水后，下一次首屏能读到新数据。
- Redis 故障时接口仍可用，仅延迟上升。
- 缓存 key 包含 `userId`，不存在跨用户读取。

### 回滚

删除缓存读写逻辑即可，无数据结构变更。
