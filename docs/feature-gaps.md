# LedgerPlan 账本与交易功能盘点

盘点范围：`ledger-plan-business` 下的 ledger / transaction / category 三个包，以及网关已预留的路由。

> 2026-10-23 更新：已实现的功能不再逐条列出，本文只保留仍开放的功能与工程缺口。

## 一、现状速览

- **账本**：列表（可含归档）、详情、创建（同事务初始化系统分类）、更新、归档/取消归档、删除、切换默认账本；归档账本只读、不参与默认列表、不能设为默认；有流水的账本删除时自动转为归档，归档后再删除才做逻辑删除。
- **交易**：多账本列表返回 `[{ledgerId, items, hasMore}]`；支持时间区间、复合游标、补录交易时间、标签读写，以及备注/标签关键字、金额区间、标签（AND）筛选；删除幂等，重复删除返回成功且账本金额只冲回一次。
- **分类**：树形查询、平铺查询、详情、创建、更新、删除；最多两级，系统分类不可改删，有子分类或流水的分类不可删除；归档账本下的分类不可写。
- **统计**：账本统计返回余额、交易笔数、最近交易时间、本月收支与分类占比。
- **RPC**：`ledger-plan-client` 提供账本/交易/分类契约，business 通过 `@DubboService` 暴露，所有方法显式传 `userId`。
- 写链路：`TransactionWriteManager` 在同一事务内落流水并原子累加账本金额，删除时冲回；归档账本的金额调整会被 SQL 层的 `is_archived = 0` 拦截。

## 二、P1：可用性

| 功能 | 说明 |
| --- | --- |
| 附件 | `attach_url` 只是字符串，没有上传与存储；需要文件上传接口或明确由前端传第三方 URL |
| 转账 | 两个账本之间的转入/支出，需要两笔流水 + 同事务 |

## 三、P2：增强

- 流水导入导出（CSV / Excel）、批量删除。
- 周期记账、账单提醒。
- 预算与报表模块：网关已预留 `/budget`、`/report`、`/plan` 权限，业务侧尚未实现。
- 多币种与汇率；跨账本汇总目前只能按同一币种理解。
- 账本共享 / 多人协作，需要扩展权限模型。
- 操作审计、回收站恢复。

## 四、还缺什么（2026-10-23 复核）

### 已落地行为（本次）

- **账本归档**：新增 `ledger.is_archived` / `archived_at`；`POST /ledger/command/archive/{ledgerId}`、`POST /ledger/command/unarchive/{ledgerId}`。归档账本对交易/分类写入返回「账本已归档，不能修改」，也不会出现在默认列表；`POST /ledger/query/list` 可传 `{"includeArchived": true}` 查看全部。
- **删除策略**：默认账本仍不可删除。有流水的普通账本删除时自动归档并返回 `{ledgerId, deleted:false, archived:true}`；已归档且有流水的账本再次删除才执行逻辑删除，返回 `{ledgerId, deleted:true, archived:false}`。
- **分类初始化**：创建账本时在同一事务写入 11 个系统一级分类与 18 个二级分类（收入/支出两组）。
- **交易列表**：`POST /transaction/listTransactionByLeger` 返回 `List<TransactionLedgerPageVO>`，即 `[{ledgerId, items, hasMore}]`，`hasMore` 由多取一条判定。
- **账本统计**：`POST /ledger/query/statistics/{ledgerId}` 返回累计转入/转出、余额、交易笔数、最近交易时间、本月收支与本月分类占比。
- **查询筛选**：交易查询支持 `keyword`（备注/标签模糊）、`minAmount`/`maxAmount`、`tags`（多个标签按 AND 匹配）。
- **删除幂等**：已逻辑删除或并发删除的交易再次删除直接返回成功；删除时先做条件更新、只有真正删掉记录才冲回账本金额，避免并发重复冲回。

> 数据库需先执行 [sql/ledger_archive.sql](../sql/ledger_archive.sql) 增加 `is_archived`、`archived_at` 列并重建 `idx_ledger_user_list`，否则账本查询/写入会因缺列失败。

### 第一优先（功能完整性）

1. **附件上传**：`attach_url` 只是字符串，没有上传、存储、鉴权，也没有文件大小/类型限制。
2. **转账**：两个账本之间转钱需要两笔流水 + 同事务，现在只能让用户手工记两笔。
3. **账户/资产**：网关已放行 `/account/**`，但没有表和接口；支付渠道只是枚举，无法维护每个渠道的余额。
4. **导入导出/批量删除**：CSV/Excel 导入导出、批量删除，记账迁移和清账都依赖它。
5. **更新语义与字段**：交易更新仍是全量提交，建议改 PATCH；`description` 在请求里存在但表无对应列。
6. **多币种与汇率**：账本有 `currency`，但跨账本汇总、统计都按同一币种理解。

### 第二优先（平台能力）

8. **预算/报表/计划**：`/budget`、`/report`、`/plan` 网关已预留，业务侧没有对应包。
9. **Agent 模块**：`ledger-plan-agent` 目前是空模块，`/agent` 路由和 `agent:execute` 权限已预留。
10. **共享协作、审计/回收站、周期记账与提醒**：多人账本、操作留痕、误删恢复、定期账单。

### 工程与安全缺口（建议同期补）

- **Dubbo 端口无鉴权**：RPC 用显式 `userId`，但端口一旦暴露，调用方可伪造任意用户；需要网络隔离，或在 RPC 层加 token/filter。
- **RPC 幂等令牌获取**：账本/交易 RPC 创建要求幂等令牌，但 client 只暴露了业务接口，没有 RPC 版 `generate token`。
- **分类树扇出**：一级分类多时同样会占满 `ledgerPlanTaskExecutor`；后续应接 Redis 缓存或改为一次查询。
- **金额对账**：账本累计金额没有校准/修复入口，历史脏数据或异常回滚后无处对账。

## 五、建议顺序

1. 第一优先：附件 → 转账 → 账户 → 导入导出 → PATCH 语义。
2. 查询容量治理继续按 [版本迭代计划](iteration-plan.md) 推进 v1.2、v1.3；平台能力（预算/报表/Agent）独立排期。
3. 上线前务必先执行 [sql/ledger_archive.sql](../sql/ledger_archive.sql)，并回归归档账本的读写与默认账本切换。
