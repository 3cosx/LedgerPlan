# LedgerPlan 架构评审

> 评审时间：2026-10-23
> 范围：gateway / user / business / common 及 client、agent 模块
> 说明：已修复的 P0 项与落地记录已从本文删除，只保留未完成事项。

---

## 一、总体判断

当前架构为「网关 + 用户服务 + 业务服务（账本/流水/分类）」，业务内部按 controller → 聚合服务 → 领域服务 → mapper 分层。

**做得好的地方：**

- 网关统一鉴权，并按路径校验角色/权限；
- 写路径使用 `TransactionTemplate`，流水与账本金额同成败；
- 具备逻辑删除、乐观锁、统一异常出口、MapStruct 转换；
- 配置通过 Nacos 外置，具备多环境演进基础。

当前待办集中在 P1 架构改进（模块边界、响应结构、可观测性、信任边界）与第五节代码层优化。

---

## 二、P1：架构层面改进

### 2.1 空模块 agent

`ledger-plan-agent` 目前只有 pom 和 target，没有源码；网关将 `/agent/**` 路由到 business，但 agent 服务并不存在。`ledger-plan-client` 已存放 RPC 契约。

**建议：** 要么落地 agent 服务并通过 client 契约调用 business，要么删除空模块，避免长期保留空壳。

### 2.2 common 过重

common 当前包含 servlet web、mybatis-plus、redis、sa-token、mysql 驱动。任何模块引入 common 都会被迫带上全部技术栈；gateway 是 WebFlux，一旦依赖 common 会因 servlet 冲突无法启动。

**建议：**

- 拆分为 `common-core`、`common-web`、`common-mybatis`、`common-security`；
- 或至少用 `@ConditionalOnWebApplication(type = SERVLET)` 隔离 servlet 配置。

### 2.3 分层不统一

- `ledger/domain/convert` 与 `ledger/dto/convert` 并存；
- domain service 直接返回 DTO；
- 实体构造依赖 DTO 转换（如 `Transaction.create` 调用 MapStruct）。

**建议：** 收敛为 `interfaces`（controller/DTO）→ `application`（聚合服务/写管理器）→ `domain`（实体/领域逻辑）→ `infrastructure`（mapper）。DTO 只出现在接口层与应用层。

### 2.4 读模型与响应结构

已改为分组响应 `[{ledgerId, items, hasMore}]`，`hasMore` 由多取一条判定，分类平铺 `categoryId/categoryName`。

剩余问题：多账本仍是按账本 fan-out；账本较多时应改为单条 `ledger_id IN (...)` 查询或内存分组；报表与统计走独立读模型，不要直接查流水表。

### 2.5 数据库版本化

`sql/business_schema.sql` 与 `sql/p0_integrity_indexes.sql` 已提供全量 DDL 与索引，但仍缺少版本化迁移工具，环境间变更无法追踪。

**建议：**

- 引入 Flyway 或 Liquibase，将所有模块 DDL 版本化；
- `transaction` 是 MySQL 关键字，建议改名为 `ledger_transaction`；
- 后续新增索引需随迁移脚本一起评审。

### 2.6 审计与金额模型

- 流水可被原地修改，历史不可追溯；
- 账本币种可修改，但流水没有币种快照；
- 金额列需确认是 `DECIMAL(18,2)`，入参需限制 scale。

**建议：**

- 增加操作日志表或 outbox 事件表，记录增删改前后值；
- 流水增加币种快照，或禁止已有流水的账本变更币种。

### 2.7 线程上下文传播

`UserContextHolder` 基于 ThreadLocal，线程池中无法获取。当前异步任务都显式传参，暂未出问题；后续新增异步任务时容易踩坑。

**建议：**

- 线程池配置 `TaskDecorator` 复制上下文；
- 或保持「先取 userId，再显式传入任务」的约定并写进规范。

### 2.8 网关重复读取 Redis

`GatewayAuthConfiguration.java:58` 与 `UserContextHeaderFilter.java:43` 各读取一次 session。

**建议：** 将 session 写入 exchange attributes 复用，或合并为一个 filter。

### 2.9 下游信任边界

业务直接信任 `X-User-Id`，只要 4083 端口可达即可伪造身份；`UserContextInterceptor.java:25` 在无头时直接放行。

**建议：**

- 安全组/网络策略仅允许网关访问业务端口；
- 网关对用户头做 HMAC 签名，或业务校验 JWT；
- 受保护路径改为 fail-closed。

### 2.10 CORS 配置

`allowed-origin-patterns: *` + `allow-credentials: true` 意味着任意站点可携带凭证调用接口。

**建议：** 改为显式域名列表，按环境配置。

### 2.11 可观测性

当前没有 actuator、micrometer、tracing，线程池、Hikari、慢 SQL、熔断状态均不可见。

**建议：**

- 引入 actuator + prometheus + Micrometer Tracing；
- 网关透传 traceId，下游日志统一输出；
- 补充业务指标：记账 QPS、失败率、账本金额更新冲突数、查询 P99。

### 2.12 配置与密钥

数据库默认密码写在 yml 中，Nacos 默认关闭。

**建议：** 改用环境变量或密钥管理，生产 profile 独立配置。

### 2.13 命名与 API 规范

- `listTransactionByLeger` 拼写错误（Ledger）；
- `attach_url` 混用下划线命名；
- `TransactionType` 字段首字母大写；
- 接口未做版本化。

**建议：** 统一 Java 命名规范，接口前缀 `/v1`，避免后续 API 固化。

---

## 三、目标形态

短期保持「模块化单体 + 网关」：

- business 内部 ledger / transaction / category 通过 adapter 与接口交互，不跨包直接引用 mapper；
- 网关负责认证、限流、熔断、路由；
- Redis 承担会话、幂等、热点缓存；
- MySQL DDL 与索引版本化。

中期演进：

- 报表/统计拆分为独立读模型（汇总表或 ES）；
- 写路径使用 outbox 事件更新汇总数据；
- agent 独立成服务，通过 client 契约调用 business。

**不建议现在拆分 ledger 与 transaction**：二者处于同一事务，拆分将引入分布式事务，收益远小于成本。

---

## 四、路线图

### P1（2-4 周）

- [ ] 拆分 common 模块
- [ ] 线程池上下文传播
- [ ] 调整分组查询响应结构
- [ ] 接入 actuator / metrics / tracing
- [ ] 收敛 CORS 与下游信任边界
- [ ] 增加同账本高并发记账测试

### P2（持续）

- [ ] 报表读模型 / CQRS
- [ ] outbox 与汇总事件
- [ ] 热点缓存
- [ ] agent 模块落地
- [ ] CI + Testcontainers 集成测试

---

## 五、2026-10-23 代码层优化复核（幂等与响应速度）

只列「改代码就能拿到收益」的点，按投入产出排序。

### 5.1 P0：先做，收益最大

#### (1) 分类树从 1+N 次查询改为 1 次查询

现状：`CategoryAggregateService#listTree` 先查顶级分类，再为每个父分类提交一个 `CompletableFuture` 到 `ledgerPlanTaskExecutor`，`allOf().orTimeout(3s)`。父分类 N 个就是 N+1 条 SQL + N 个任务；线程池 queue=100、AbortPolicy，父分类多或并发高时会直接抛「系统繁忙」。

改法：分类最多两级，直接一条 SQL 取该账本全部未删除分类，按 `parent_id` 在内存分组：

```sql
SELECT ... FROM category
WHERE ledger_id = ? AND is_deleted = 0 /* AND type = ? */
ORDER BY sort, id
```

内存组装 O(n)，通常 < 200 行。收益：查询次数从 N+1 降到 1，去掉了线程池竞争、超时分支和 `RejectedExecutionException` 处理。现有 `idx_category_ledger (ledger_id, is_deleted, type, sort)` 已能覆盖过滤与排序，不需要新增索引；如果日后仍要按父分类单独查，再补 `(ledger_id, is_deleted, parent_id, sort, id)`。

之前要求「先查父再并发查子」，在两级分类下并没有带来吞吐收益，只放大了连接数和线程数。Redis 缓存留到 5.2。

#### (2) 幂等改为客户端生成 key，去掉换令牌的额外往返

现状：

- 每次写之前前端先调 `POST /idempotency/token`，多一次 RTT（移动网络 100–300ms），写请求量翻倍；
- `TransactionAggregateService:137`、`LedgerAggregateService:71` 在参数校验和业务执行之前就 `consume`，业务返回 400 时令牌已烧掉，用户改完重试必须再换令牌；
- 重复提交返回 400「请求重复提交」，客户端拿不到首次请求的结果。

改法：

1. 前端本地生成 `Idempotency-Key`（UUID）直接随写请求提交，删除换令牌接口；
2. Redis 状态机 `PROCESSING -> SUCCESS / FAILED`，仍用 Lua 原子抢占；
3. 成功时把响应体一起缓存，重复 key 直接回放首次响应（HTTP 200 + 相同 body）；
4. 可判定失败（参数校验、404、业务 400）时删除 key，允许客户端用同一 key 重试；5xx / 结果未知保持 PROCESSING 直到 TTL（24h），避免重复写账。

收益：少一次 HTTP 往返、少一半写请求、重试语义正确，且不再需要「令牌用完再申请」的客户端逻辑。代价是要定义「可重试失败」的边界。

#### (3) 写路径消除多余的账号校验与回查

- `LedgerAdapter#verifyOwner` 走 `LedgerService#getLedger`，把整行查出来再转 DTO，只为判断存在。改成 `exists(userId, ledgerId)`（`SELECT 1`），少读 10+ 列和一次 MapStruct 转换。
- 创建交易时 `verifyOwner` 与随后的原子 `adjustAmount` 重复校验归属：`adjustAmount` 单条 UPDATE 已经带 `user_id` 条件，影响行数为 0 即可判定不存在。保留一次校验即可（更新交易金额差为 0 时仍需显式校验）。
- `setDefaultLedger` 目前是 4 次查询：`getRequiredLedger` → `clearDefault` → `markDefault` → `getLedger`。首次查到的实体直接用来构造 VO，3 次即可；`clearDefault` 只在确实存在默认账本时才执行。
- `createLedger` 的 `ensureNameAvailable` + `hasDefaultLedger exists` + insert 是 3 次往返，数据库已有 `uk_ledger_user_active_name`、`uk_ledger_user_default`。在 Redis 用户锁内可直接插入并捕获 `DuplicateKeyException` 翻译成业务错误，省 2 次查询；锁的作用也随之弱化。

#### (4) 修正超时层级倒挂

`ledger-plan-business/src/main/resources/application.yml:24` 的 `connection-timeout: 30000` 远大于网关 `response-timeout: 5s`。连接池打满时，业务侧请求在池上排队 30 秒，网关 5 秒已经超时返回，但线程和连接仍在占用，故障被放大。

建议：

| 层级 | 当前 | 建议 |
| --- | --- | --- |
| Hikari connection-timeout | 30s | 2–3s |
| MySQL socketTimeout / max_execution_time | 未配置 | 3s |
| Redis timeout | 3s | 500ms–1s |
| 网关 response-timeout | 5s | 保持，> 业务 3s |

目标是「最内层最先失败」，任何一层超时都不要超过它的上游。

### 5.2 P1：中期收益

| 优化点 | 现状 | 改法 |
| --- | --- | --- |
| 多账本扇出 | `TransactionAggregateService:108-128` 每个账本一个 `CompletableFuture` | 按 v1.2 计划合并为单条 UNION ALL，线程池只留给真正的并行任务 |
| 虚拟线程 | Tomcat 仍用平台线程 | 开 `spring.threads.virtual.enabled=true`，但 Hikari 仍是 20，必须同步调小/调优连接超时，否则只是把排队点从线程池挪到连接池 |
| 分类树缓存 | 无 | Redis key `category:tree:{ledgerId}:{type}:{version}`，账本 `version` 变更即失效；TTL 30min。Redis 3.2 用 `SET EX`，不用 KEEPTTL |
| 首屏缓存 | 无 | 交易首页按 `ledgerId` + 最大 `id` 水位缓存，写交易时删 key，只缓存第一页 |

### 5.3 RPC 与边界

- Dubbo 端口 20880 目前无鉴权，接口把 `userId` 当普通参数。任何能连到端口的人都能以任意用户身份读写。至少做网络隔离/白名单；进一步加内部调用凭证（网关或服务间签名），并在 provider 上开启参数校验（`@Validated` + `validation="true"`）。
- RPC 绕过网关的限流和幂等头处理：RPC 创建交易需要显式带幂等 key，或在 client 契约里补 `idempotencyKey` 参数。
- RPC 直接复用聚合服务是合理的，但 `userId` 必须来自受信凭证而不是调用方自报。

### 5.4 可观测性

- 接入 Actuator + Micrometer，暴露 Hikari 活跃/等待连接数、`ledgerPlanTaskExecutor` 队列深度、Dubbo 调用耗时、各接口 p99。
- 网关生成 `traceId` 写入请求头，业务侧 MDC 透传，日志格式统一带上 `traceId/userId`。
- 慢 SQL 日志阈值 500ms，配合 `max_execution_time` 定位问题。

### 5.5 建议顺序

1. 分类树单查询（改动小，直接去掉线程池风险）。
2. 幂等改客户端 key + 响应回放。
3. 写路径去掉 `verifyOwner` 回查、`setDefaultLedger` 少一次查询。
4. 超时层级倒挂修正。
5. 单条 UNION ALL 多账本查询。
6. RPC 鉴权与校验、可观测性、缓存。

前 4 项都属于局部改动，不改表结构、不改前端协议（幂等除外），适合作为下一轮迭代。

---

## 六、备注

- `updateTransaction` 未强制幂等令牌：更新逻辑会基于数据库当前值重算金额差值，重复提交不会重复累加，属于天然幂等。
- 幂等令牌在业务失败后仍保持 USED 状态，客户端需重新申请令牌再重试；这是为了避免「提交结果未知」时重复写账。该行为计划在 5.1(2) 中调整。
