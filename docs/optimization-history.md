# LedgerPlan 优化历程（初始化 → 2026-10-24）

> 本文记录项目从模块搭建到当前状态的功能补齐、一致性治理、幂等与并发优化，作为回顾和交接索引。
> 相关文档：[架构评审](architecture-review.md)、[功能盘点](feature-gaps.md)、[版本迭代计划](iteration-plan.md)、[user 与 gateway](user-gateway.md)。

## 一、总览

| 阶段 | 主题 | 关键产出 | 状态 |
| --- | --- | --- | --- |
| 0 | 基础骨架 | 模块拆分、邮箱验证码登录、RBAC 权限、网关鉴权/限流/熔断、统一异常出口、RPC 契约 | 已完成 |
| 1 | 业务闭环 | 账本、分类、交易 CRUD；多账本流水查询；RPC provider | 已完成 |
| 2 | 一致性 | 流水与账本金额同事务、金额原子 SQL、乐观锁、逻辑删除、数据库唯一约束 | 已完成 |
| 3 | 并发控制 | 用户级分布式锁；从手写 Redis 锁演进为 `@DistributeLock` 注解 | 已完成 |
| 4 | 幂等防重 | 幂等 token 接口；消费逻辑从业务层抽离到 `@Idempotent` 切面；交易删除幂等 | 已完成 |
| 5 | 查询与容量 | 首屏只查默认账本、复合游标、`hasMore`、筛选增强、查询超时与线程池治理 | v1.1 已完成，v1.2/v1.3 待启动 |
| 6 | 账本生命周期 | 默认分类初始化、归档优先删除、默认账本保护、账本统计 | 已完成 |
| 7 | 工程化 | common 自动配置、AOP 依赖治理、单测补齐、文档同步 | 持续 |

---

## 二、阶段 0：基础骨架与信任边界

**模块划分**

- `ledger-plan-common`：统一返回 `Result`、`BizException`/`ErrorCode`、全局异常处理、用户上下文、MyBatis-Plus 配置、线程池自动配置。
- `ledger-plan-user`：邮箱验证码登录、Sa-Token 会话、角色与权限查询。
- `ledger-plan-gateway`：路由、Sa-Token 鉴权、按路径校验角色/权限、透传 `X-User-Id`、限流与熔断。
- `ledger-plan-business`：账本、分类、交易三个业务包。
- `ledger-plan-client`：Dubbo RPC 契约与 DTO，供 agent 等下游调用。
- `ledger-plan-agent`：当前为空模块，路由已预留。

**网关侧防护**

- 用户服务路由 `/auth/**`、`/user/**`：按用户 20 req/s（突发 40）限流，独立熔断器。
- 业务路由 `/ledger/**`、`/transaction/**`、`/category/**`、`/idempotency/**` 等：按用户 30 req/s（突发 60）限流，独立熔断器，5s 响应超时。
- 限流 key 优先取登录用户（`user:{userId}`），未登录的白名单接口退化为 IP（`ip:{ip}`）。
- CORS、Nacos 配置、服务发现均通过环境变量切换，本地默认可关闭 Nacos。

**统一约定**

- 所有业务异常转换为统一 JSON；参数校验、权限、未登录都走同一出口。
- 所有实体使用逻辑删除、`created_at/updated_at`、`version` 乐观锁字段。
- RPC 方法显式传 `userId`，不依赖线程上下文，保证跨进程可调用。

---

## 三、阶段 1：业务闭环

| 领域 | 能力 |
| --- | --- |
| 账本 | 列表（可含归档）、详情、创建、更新、归档/取消归档、删除、切换默认 |
| 分类 | 树形查询、平铺查询、详情、创建、更新、删除；最多两级；系统分类不可改删 |
| 交易 | 多账本分页查询、详情、创建、更新、删除；类型、分类、支付渠道、标签、备注、附件 URL |
| RPC | 账本、交易、分类契约；business 通过 `@DubboService` 暴露 |

关键接口：

- `POST /ledger/command/*`、`POST /ledger/query/*`
- `POST /transaction/listTransactionByLeger`、`/detail`、`/createTransaction`、`/updateTransaction`、`/deleteTransaction`
- `POST /category/query/*`、`POST /category/command/*`
- `POST /idempotency/token`

---

## 四、阶段 2：一致性与并发

### 4.1 流水与账本金额同事务

`TransactionWriteManager` 使用 `TransactionTemplate` 包住写路径（[TransactionWriteManager.java:44](../ledger-plan-business/src/main/java/cn/cosx/ledgerplan/business/transaction/service/TransactionWriteManager.java#L44)）：

- 创建：校验账本可写 → 校验分类 → 落流水 → 累加账本金额；
- 更新：按「冲回旧值 + 记新值」计算差额，再更新流水；
- 删除：先逻辑删除，只有真正删掉记录才冲回金额。

流水与账本金额同成功、同回滚，不存在一边写入一边失败的中间态。

### 4.2 账本金额原子更新

`LedgerMapper.adjustAmount` 用单条 `UPDATE` 完成累加（[LedgerMapper.java:19](../ledger-plan-business/src/main/java/cn/cosx/ledgerplan/business/ledger/domain/mapper/LedgerMapper.java#L19)）：

```sql
UPDATE ledger
SET total_in_amount  = CASE WHEN #{type} = 1 THEN COALESCE(total_in_amount, 0) + #{delta} ELSE total_in_amount END,
    total_out_amount = CASE WHEN #{type} = 2 THEN COALESCE(total_out_amount, 0) + #{delta} ELSE total_out_amount END,
    version = COALESCE(version, 0) + 1
WHERE id = #{ledgerId} AND user_id = #{userId}
  AND is_deleted = 0 AND is_archived = 0
```

- 避免「读-改-写」在并发记账时丢失更新；
- 影响行数为 0 即表示账本不存在、不属于该用户或已归档；
- 归档账本在 SQL 层就被拦截，应用层 `verifyWritable` 只是提前给出友好提示。

### 4.3 其他一致性手段

- **乐观锁**：账本、分类、交易均带 `@Version`，并发修改返回「已变更，请刷新后重试」。
- **逻辑删除**：MyBatis-Plus `@TableLogic`，删除是条件更新，影响行数可判断并发输赢。
- **唯一约束**：账本名、默认账本由数据库生成列唯一索引兜底（见阶段 6）。
- **归档只读**：交易的创建/更新/删除、分类的写操作都先校验账本未归档。

---

## 五、阶段 3：并发控制（分布式锁的演进）

### 5.1 第一版：手写 Redis 锁

最初在 `LedgerAggregateService` 内部实现：

- key：`lock:ledger:write:{userId}`；
- `setIfAbsent(key, UUID, 10s)` 抢锁，失败立即抛「操作过于频繁，请稍后重试」；
- 解锁用 Lua 比较 value 后删除，避免误删他人的锁。

问题：Redis 代码混在业务服务里、固定 TTL 可能在慢 SQL 时提前释放、每个写方法都要包一层 `withUserWriteLock`。

### 5.2 第二版：`@DistributeLock` 注解（NFTurbo 风格）

在 common 中新增通用锁组件：

- [DistributeLock.java](../ledger-plan-common/src/main/java/cn/cosx/ledgerplan/common/lock/DistributeLock.java)：`scene`、`key`、`keyExpression`（SpEL）、`expireTime`、`waitTime`；
- [DistributeLockAspect.java](../ledger-plan-common/src/main/java/cn/cosx/ledgerplan/common/lock/DistributeLockAspect.java)：Redisson `RLock`，锁键 `scene#key`，获取失败抛业务异常，`finally` 中只有 `isHeldByCurrentThread()` 才解锁；
- 切面 `@Order(Integer.MIN_VALUE + 1)`，保证锁在事务外层，先加锁再开事务；
- `expireTime` 默认 `-1`，由 Redisson 看门狗自动续期，避免业务执行慢导致锁提前失效；
- [LedgerPlanLockAutoConfiguration.java](../ledger-plan-common/src/main/java/cn/cosx/ledgerplan/common/config/LedgerPlanLockAutoConfiguration.java)：`@ConditionalOnMissingBean` 注册切面，已加入 `AutoConfiguration.imports`；
- common 显式引入 `spring-boot-starter-aop`。

### 5.3 落地方式

账本六个写方法统一加锁：

```java
@DistributeLock(scene = "lock:ledger:write", keyExpression = "#userId", waitTime = 0)
```

- `waitTime = 0` 保留原有的快速失败语义，同一用户并发写直接提示「操作过于频繁」；
- 锁范围是「同一用户的所有账本写操作」，覆盖名称唯一校验、首个账本设默认、默认账本切换等 check-then-act；
- 锁在 `LedgerAggregateService` 的 userId 重载上，HTTP 与 RPC 都会经过 Spring 代理。

### 5.4 自调用问题的处理

原 controller 调用的是无 userId 重载，聚合服务内部再调用 userId 重载，属于 Spring 自调用，注解不会生效。
处理方式：

- controller 统一解析 `currentUserId()`，直接调用 userId 重载；
- 删除无 userId 的写重载，避免后续再出现绕过锁的调用路径；
- 读接口的重载保留，不影响查询链路。

---

## 六、阶段 4：幂等与防重

### 6.1 幂等 token

- 客户端先调用 `POST /idempotency/token` 获取一次性 token；
- 写请求通过请求头 `X-Idempotency-Token` 携带；
- Redis key：`idempotency:{userId}:{token}`，状态 `PENDING -> USED`，TTL 10 分钟；
- 消费用 Lua 原子完成，多实例并发只有一个请求能成功（[IdempotencyService.java:43](../ledger-plan-business/src/main/java/cn/cosx/ledgerplan/business/idempotency/IdempotencyService.java#L43)）；
- 兼容 Redis 3.2，不使用 `KEEPTTL`、`GETDEL`。

### 6.2 从业务层抽离到 AOP

第一版是在账本/交易聚合服务里直接调用 `IdempotencyService.consume()`，业务代码依赖 Redis。
第二版改为入口切面：

- `@Idempotent` 标在 HTTP controller 或 RPC 实现方法上；
- `@IdempotencyUser`、`@IdempotencyToken` 标在 RPC 方法参数上；
- [IdempotencyAspect.java](../ledger-plan-business/src/main/java/cn/cosx/ledgerplan/business/idempotency/IdempotencyAspect.java) 优先读取注解参数，HTTP 场景回退到 `UserContextHolder` + 请求头；
- 账本/交易聚合服务不再依赖 `IdempotencyService`，只保留业务逻辑。

### 6.3 交易删除幂等

`TransactionWriteManager.delete` 采用「先删后冲回」：

1. `getIncludingDeleted` 查询包含已删除记录，且 `INNER JOIN ledger` 校验归属；
2. 已删除直接返回成功；
3. `removeById` 条件逻辑删除，影响行数为 0 说明并发中已被别人删除，直接返回；
4. 只有真正删除成功的这次调用才冲回账本金额。

效果：重复删除返回成功，金额只冲回一次；并发删除也只有一个赢家。

### 6.4 更新为什么没有加幂等 token

- 更新按数据库当前值计算差额，重复提交的第二次请求差额为 0，不会重复累加；
- `@Version` 防止并发覆盖；
- 当前限制：服务端没有接收客户端版本号，网络导致的「旧请求后到」仍可能覆盖新值，如需强保证应增加客户端 `version`/`updatedAt` 校验。

### 6.5 一次创建请求经过的防线

```text
网关鉴权/限流
  → controller @Idempotent（消费 token）
  → LedgerAggregateService @DistributeLock（用户级串行）
  → 事务：插入账本 + 初始化分类
  → 数据库唯一索引兜底
```

四层职责不同：token 防重放、锁防并发竞态、事务保证同成败、唯一索引保证最终不重复。

---

## 七、阶段 5：查询与容量治理

### 7.1 查询隔离与分页

- 所有查询强制带 `user_id`；交易查询通过 `INNER JOIN ledger` 校验账本归属，避免越权读。
- 交易分页使用复合游标 `(transaction_time, id)`，避免深分页和同一时间点的重复/漏读。
- 每页多取一条判断 `hasMore`，返回结构统一为 `[{ledgerId, items, hasMore}]`。
- 单次最多查询 20 个账本，单账本 `size` 限制 1~100，默认 20。

### 7.2 首屏优化（v1.1）

- `transactions` 为空时只查默认账本，首屏不再扇出全部账本；
- 单账本请求直接在请求线程执行，不占用 `ledgerPlanTaskExecutor`；
- 多账本仍并行查询，保持返回顺序与请求顺序一致。

### 7.3 筛选增强

交易查询支持：

- `keyword`：备注、标签模糊匹配；
- `minAmount` / `maxAmount`：金额区间；
- `tags`：多个标签按 AND 匹配（`FIND_IN_SET`）；
- `type`、`categoryId`、`payChannel`、时间区间、复合游标。

### 7.4 仍存在的容量风险

- 2~20 个账本仍按账本 fan-out，每个账本一个线程池任务，共享 `ledgerPlanTaskExecutor`；
- 分类树仍是「先查一级，再并行查子分类」，N+1 次查询；
- 线程池队列满时 `AbortPolicy` 返回「系统繁忙」，查询超时 3s。

对应计划：

- v1.2：多账本合并为单条 `UNION ALL`，每请求 1 条连接；
- 分类树：改为一次查询 + 内存分组（[architecture-review.md](architecture-review.md) 5.1）；
- v1.3：首屏结果 Redis 缓存，写交易时失效。

---

## 八、阶段 6：账本生命周期与统计

### 8.1 创建账本初始化系统分类

创建账本与初始化分类在同一事务内完成：

- 11 个一级分类：收入 4 个、支出 7 个；
- 18 个二级分类；
- 系统分类 `is_system = 1`，不可修改、不可删除。

### 8.2 归档与删除

- 新增 `is_archived`、`archived_at`；
- 归档账本只读，不参与默认列表，不能设为默认，默认账本也不能归档；
- 删除普通账本时，如果存在流水且未归档，先自动归档并返回 `{deleted:false, archived:true}`；
- 已归档账本再次删除才执行逻辑删除，返回 `{deleted:true, archived:false}`；
- 默认账本不能删除，必须先切换默认。

### 8.3 默认账本的数据库保证

`ledger` 表使用两个生成列 + 唯一索引：

```sql
active_ledger_name = IF(is_deleted = 0, ledger_name, NULL)
default_owner      = IF(is_deleted = 0 AND is_default = 1, user_id, NULL)

UNIQUE KEY uk_ledger_user_active_name (user_id, active_ledger_name)
UNIQUE KEY uk_ledger_user_default (default_owner)
```

- 未删除账本名称不重复；逻辑删除后名称可复用；
- 一个用户最多一个默认账本，应用层漏判也无法写入第二条。

应用层再加一层：默认切换在事务内先 `clearDefault` 再 `markDefault`，并把 `DuplicateKeyException` 翻译成业务提示。

### 8.4 账本统计

`POST /ledger/query/statistics/{ledgerId}` 返回：

- 累计转入、累计转出、余额；
- 交易笔数、最近交易时间；
- 本月收入、本月支出、本月结余；
- 本月分类占比（按收入/支出分别计算）。

统计查询走交易表的聚合 SQL，不把全量流水加载到内存。

---

## 九、关键设计决策与边界

| 问题 | 结论 | 原因 / 边界 |
| --- | --- | --- |
| 分布式锁能防重复提交吗 | 不能 | 锁只串行化；第一个请求完成后，重试仍会再执行一次 |
| 为什么 token 在写库前消费 | 防止「结果未知」时重复写账 | 代价是业务失败也会烧掉 token，重试需重新申请 |
| 有 token 为什么还要唯一索引 | Redis 不是真相源 | Redis 丢失、token 过期、直连数据库、多实例都要靠数据库兜底 |
| 为什么删除先删记录再冲回金额 | 让并发删除只有一个赢家 | 只有真正删除成功的一次才调整账本，避免重复冲回 |
| 为什么更新不加分布式锁 | 更新基于当前值计算差额，天然收敛 | 并发覆盖由 `@Version` 拦截；旧请求后到仍可能覆盖新值 |
| 为什么锁快速失败 | 避免同一用户请求在锁上堆积 | 代价是高并发下部分请求直接收到「操作过于频繁」 |
| 为什么账本删除重复调用返回 404 | 当前删除先查未删除账本 | 与交易删除的幂等语义不一致，前端不能无脑重试 |

**已知边界**

1. 幂等 token 不缓存首次响应，重复请求返回 400，而不是回放首次结果。
2. 交易创建没有落库的业务幂等键，去重依赖 Redis token；Redis 故障或 token 过期后无法识别重复。
3. 账本删除重复调用返回「账本不存在」，交易删除重复调用返回成功。
4. 分布式锁只加在 `LedgerAggregateService` 的写方法上，直接调用 `LedgerService` 会绕过锁（数据库唯一索引仍兜底）。
5. RPC 端口无鉴权，`userId` 由调用方传入；端口暴露即可伪造身份。
6. 网关 CORS 仍允许任意来源携带凭证。
7. Hikari `connection-timeout=30s` 大于网关 5s 响应超时，连接池打满时存在排队放大风险。
8. 缺少 Flyway/Liquibase，DDL 靠手工脚本；缺少 actuator/metrics/tracing。

---

## 十、接口与数据库变更清单

**接口协议**

- 写接口幂等头：`X-Idempotency-Token`；
- 获取 token：`POST /idempotency/token`；
- 交易列表返回：`[{ledgerId, items, hasMore}]`；
- 账本归档：`POST /ledger/command/archive/{ledgerId}`、`/unarchive/{ledgerId}`；
- 账本统计：`POST /ledger/query/statistics/{ledgerId}`；
- RPC 创建：`create(userId, request, idempotencyToken)`。

**数据库脚本**

| 脚本 | 用途 |
| --- | --- |
| `sql/business_schema.sql` | ledger/category/transaction 全量 DDL、生成列唯一索引、查询索引 |
| `sql/ledger_archive.sql` | `is_archived`、`archived_at` 及列表索引 |
| `sql/p0_integrity_indexes.sql` | 存量库补齐唯一索引 |
| `sql/migration_ledger_amount_split.sql` | 账本金额拆分为累计转入/转出 |
| `sql/schema.sql`、`rbac_migration.sql`、`permission_v2.sql` | 用户、角色、权限 |

**索引**

- `idx_tx_ledger_time (ledger_id, is_deleted, transaction_time, id)`：账本内按时间倒序翻页与游标；
- `idx_tx_ledger_category_time (ledger_id, category_id, is_deleted, transaction_time)`：按分类筛选；
- `idx_ledger_user_list`：账本列表；
- `idx_category_ledger`：分类树/平铺查询。

---

## 十一、测试与验证

当前单元测试：

- common：8 个（用户上下文拦截器、分布式锁切面）；
- business：21 个（分类、账本、交易、幂等、写管理器）。

重点覆盖：

- `TransactionWriteManagerTest`：重复删除、正常删除顺序、并发删除、记录不存在；
- `IdempotencyAspectTest`：HTTP 请求头 + 用户上下文、RPC 注解参数；
- `DistributeLockAspectTest`：SpEL 取键、抢锁失败不执行业务、固定 key 优先级；
- `TransactionAggregateServiceTest`：首屏默认账本、单账本不走线程池、多账本顺序；
- `LedgerAggregateServiceTest`：统计聚合与空数据兜底。

验证命令：

```bash
./mvnw -pl ledger-plan-business -am test
```

---

## 十二、下一步建议

**P0：资金写入的幂等底线**

1. 交易表增加客户端请求号 `request_no`，建 `UNIQUE(user_id, request_no)`；插入与金额调整同事务，冲突时查询并返回已创建交易。
2. 或者把幂等 token 落库成幂等表，与业务同事务提交，并支持响应回放。

**P1：容量与边界**

1. v1.2：多账本查询合并为单条 `UNION ALL`，去掉 fan-out。
2. 分类树改为一次查询 + 内存分组。
3. 修正超时层级：Hikari 2~3s、MySQL 查询超时 3s、Redis 500ms~1s，均小于网关 5s。
4. RPC 增加内部鉴权，并在 client 补幂等 token 获取接口。
5. 账本删除对齐交易删除的幂等语义。

**P2：平台能力**

1. actuator + Micrometer + traceId；
2. Flyway/Liquibase 版本化迁移；
3. 首屏缓存、分类树缓存；
4. 操作审计/outbox、附件上传、转账、预算报表。
