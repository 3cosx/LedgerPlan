# LedgerPlan 记账业务重构设计

每位用户有一本账，账本下可建多个资金账户。首次访问账本或查询本人流水时，系统在同一事务内创建账本并初始化收支分类。MySQL 对 `ledger.user_id` 加唯一约束。并发首次访问返回同一个账本，账户、分类和预算通过 `ledger_id` 归属该账本。

[日程任务规划](task-planning.md)按用户和日期管理。任务的预计花费单独汇总，实际支出进入账本流水。

## 参考实现

- Firefly III 将业务交易与账户分录分开。一条交易关联资金流出的账户和资金流入的账户。LedgerPlan 可采用同样的关系表示转账，按有符号分录计算账户余额。 [交易记录](https://github.com/firefly-iii/firefly-iii/blob/main/app/Models/TransactionJournal.php) · [账户分录](https://github.com/firefly-iii/firefly-iii/blob/main/app/Models/Transaction.php) · [写入逻辑](https://github.com/firefly-iii/firefly-iii/blob/main/app/Factory/TransactionJournalFactory.php)
- Actual Budget 会同时删除一笔转账的两侧记录，预算内账户之间的转账不计入分类支出。预算限额以月份和分类为键。 [转账说明](https://github.com/actualbudget/docs/blob/master/docs/transactions/transfers.md) · [预算表迁移](https://github.com/actualbudget/actual/blob/master/packages/loot-core/migrations/1567699552727_budget.sql)

## 业务模型

| 业务对象 | 职责 |
| --- | --- |
| 账本 | 每人一本，统一币种、分类、流水和预算的归属 |
| 账户 | 记录账本内的资金存放位置，支持从有效分录汇总余额 |
| 分类 | 管理账本的收入和支出分类，保持现有两级关系 |
| 交易 | 保存业务类型、发生时间、分类、备注、标签和附件引用 |
| 账户分录 | 数据库视图 `account_entry` 根据转出和转入账户展开有符号金额。每笔转账拥有等额的一正一负两条分录 |
| 月度预算 | 按账本、月份和支出分类设限额，以当月有效支出计算预算进度 |

HTTP 和 Dubbo 使用同一个交易写入用例。账户的两个方向共用一条交易及一个金额，数据库检查约束确保转账的两个账户不同，外键确保账户和分类属于同一账本。新增、修改和逻辑删除交易会同时改变两个方向的有效分录。账户余额与账本收支按有效流水汇总。转账计入交易笔数，分类收支和月度预算只统计相应的收入或支出类型。账本有有效流水或预算后，币种锁定。账户可归档，仍可查询历史余额。

## Java 模块边界

交易的 HTTP 和 Dubbo 入口各自适配请求。写入统一提交 `TransactionDetails`，由 `TransactionWriteManager` 持有事务、按操作获取共享锁或排他锁、调用账户和分类校验并写入流水。金额范围、账户方向和交易类型规则集中在 `TransactionDetails`。列表、明细及统计通过 `TransactionQueryService` 读取。`transaction.persistence` 持有 MyBatis 映射和查询实现。

`bookkeeping` 编排首次创建账本、默认分类初始化和统计等跨模块用例。`ledger` 负责账本元数据、归属和写锁。`category` 在自己的查询中判断分类是否被有效流水引用，以保持 Java 依赖的单向性。模块共用 MySQL，外键约束数据归属，预算和账户查询直接读取有效流水。

创建分类时持有账本共享锁。多个创建请求可以同时进行，删除父分类的事务要等在先的创建完成。未删除的同级分类由数据库按账本、收支类型、父分类和名称约束唯一。

```mermaid
flowchart LR
    API[HTTP / Dubbo] --> Bookkeeping[账本业务编排]
    API --> Transactions[交易读写用例]
    Bookkeeping --> Transactions
    Bookkeeping --> Ledger[账本归属和状态]
    Bookkeeping --> Category[分类]
    Transactions --> Account[账户]
    Transactions --> Plan[日程任务]
    Transactions --> Category
    Transactions --> Ledger
    Account --> Ledger
    Category --> Ledger
    Budget[预算] --> Category
    Budget --> Ledger
```

测试使用 JDK `jdeps` 检查业务包的编译依赖，阻止模块间循环依赖及交易模型直接依赖接入层或持久化框架。模块边界参考 [Spring Modulith 的验证规则](https://docs.spring.io/spring-modulith/reference/verification.html)。

## 初始化新版业务库

在 MySQL 8.0.16 或更新版本执行 [sql/business_schema.sql](../sql/business_schema.sql)。脚本创建独立的 `ledger_plan_v2`，旧业务数据留在 `ledger_plan`。用户和权限服务继续使用 `ledger_plan`。全新环境还需运行 [sql/schema.sql](../sql/schema.sql) 初始化用户和权限。业务服务可通过 `BUSINESS_DB_URL` 连接独立的新版数据库。

如果 `ledger_plan_v2` 已按多账本版初始化，升级前执行 [sql/migration_single_ledger.sql](../sql/migration_single_ledger.sql)。该脚本会列出需要处理的多账本及归档、已删除账本。存在这些记录时，数据库会拒绝增量 DDL。脚本只加约束，保留原账本 ID 及关联数据。

已有业务库升级分类创建逻辑时，需要执行 [sql/migration_category_sibling_unique.sql](../sql/migration_category_sibling_unique.sql)。已有同级重名时，增量 DDL 会失败并保留原分类。

如果已有单账本版 `ledger_plan_v2`，先核对表结构。缺少 `plan_task` 时先运行 [任务建表脚本](../sql/migration_plan_task.sql)。缺少 `transaction.plan_task_id` 时执行一次 [任务支出关联脚本](../sql/migration_plan_task_expense.sql)。再执行 [创建回执表脚本](../sql/migration_create_receipt.sql)。历史流水的任务引用保持为空。空库直接使用完整建库脚本，无需再次执行增量脚本。

## 创建防重

一次用户确认生成一个请求号。同一笔操作在双击、超时、断线或页面刷新后重试时保留原号。金额、时间和备注完全相同的两笔独立消费可以分别入账。参考 NFTurbo 的订单标识与买家联合查重，以及 [Stripe 幂等请求](https://docs.stripe.com/api/idempotent_requests) 对同一请求号的参数校验。

- 新增流水使用 HTTP 头 `Idempotency-Key` 或 Dubbo 的 `requestId` 参数。取值为 8 至 64 位英文字母、数字、下划线或短横线。建议使用 128 位随机数的十六进制表示。新建任务和账户采用同一约定。为兼容旧客户端，任务和账户的 HTTP 创建允许省略，但省略时不保存回执。
- `create_receipt` 以用户、操作类型、请求号为主键。先占用或锁定该行，再比较请求字段摘要。首次写入与结果 ID 在同一数据库事务内提交。失败时整笔回滚。同号同内容返回原 ID，同号不同内容返回 HTTP 409。即使流水已逻辑删除，旧操作的重试也不会重新入账。
- 新增流水对账本使用共享锁，不同请求号可以并发写入。同一张回执的请求按行等待。账户归档、分类修改和流水编辑等路径仍使用排他锁。回执不按金额或短时间窗口合并，也不自动过期。
- 仅旧 HTTP 流水客户端继续使用 `X-Idempotency-Token` 和 Redis 的一次性校验。新客户端无需预取令牌。Agent 接入的权限和用户确认流程见 [RPC 规划](../ledger-plan-agent/README.md)。

要复现数据库并发测试，使用本机单独的 MySQL 测试库，库名以 `_test` 结尾。只在测试库内运行 [回执表脚本](../sql/migration_create_receipt.sql) 的 `CREATE TABLE` 部分。设置 `LEDGERPLAN_TEST_DB_URL`、`LEDGERPLAN_TEST_DB_USER` 和需要时的 `LEDGERPLAN_TEST_DB_PASSWORD`，使用 JDK 21 运行 `mvn test`。示例地址为 `jdbc:mysql://127.0.0.1:3306/ledger_plan_test`。测试使用随机请求号，保留测试回执。未配置测试地址时跳过这三项 MySQL 测试。

## 接口

账户和交易沿用 `bookkeeping:manage` 权限，预算沿用 `plan:manage` 权限。

| 请求 | 行为 |
| --- | --- |
| `GET /ledger` | 查询本人唯一账本，首次访问自动建账并初始化分类 |
| `PUT /ledger` | 更新本人账本的名称、图标、描述或可用币种 |
| `GET /account/{ledgerId}` | 查询账户及余额，归档账户也会返回 |
| `POST /account/{ledgerId}` | 创建账户，传 `accountName` 和类型 `type`（1 现金、2 储蓄卡、3 信用卡、4 支付宝、5 微信） |
| `PUT /account/{ledgerId}/{accountId}` | 修改账户名或归档状态，传 `accountName` 和 `archived` |
| `POST /transaction/createTransaction` | 新增交易，使用 `Idempotency-Key`。支出可带 `planTaskId` |
| `POST /transaction/updateTransaction` | 更新指定账本的交易，在 `transaction` 内额外传 `transactionId` |
| `POST /transaction/deleteTransaction/{transactionId}` | 逻辑删除交易，重复请求成功 |
| `POST /transaction/listTransactionByLeger` | 查询本人账本流水，`transactions` 最多传一条查询条件。可省略 `ledgerId`，按 `accountId` 筛选两个方向，按 `planTaskId` 查询某项任务的实际支出 |
| `GET /budget/{ledgerId}/{month}` | 查询分类预算、实际支出和超支状态 |
| `PUT /budget/{ledgerId}/{month}/{categoryId}` | 设置或覆盖限额，传 `limitAmount` |
| `DELETE /budget/{ledgerId}/{month}/{categoryId}` | 移除限额 |

旧版账本列表返回一条记录，旧创建接口返回同一个账本。切换默认账本、归档账本和删除账本入口已移除。Dubbo 可通过 `LedgerRpcService.getOrCreate(userId)` 直接获取唯一账本。

交易请求将交易字段放在 `transaction` 对象下。收入（`type=1`）传 `destinationAccountId` 和收入分类，支出（`type=2`）传 `sourceAccountId` 和支出分类。转账（`type=3`）传同账本下的 `sourceAccountId` 和 `destinationAccountId`，分类留空。金额必须为正且最多两位小数。Dubbo 创建、更新、详情与列表同步使用账户字段。交易附件字段为 `attachUrl`。

预算月份格式为 `yyyy-MM`。预算按流水实际所属分类统计，父子分类各自计算。超支时 `remainingAmount` 为负数，`exceeded` 为真。余额和预算查询均反映交易修改和删除后的有效记录。

## 验收

- 并发首次访问只创建一本账，分类只初始化一次。
- 收入和支出经过正常接口写入，并且能用分录重算账户余额。
- 同账本转账后，两个账户余额的变动方向相反、金额相同，账本收支和预算消费保持原值。校验失败与重复提交不会改变任何账户余额。
- 变更交易类型或删除交易后，账户余额、分类统计和预算重新计算。
- 拒绝访问其他用户的账户，拒绝交易引用跨账本或归档账户。
- 在隔离 MySQL 库验证建表与写入，并用 Maven 运行各模块回归测试。
