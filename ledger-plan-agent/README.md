# ledger-plan-agent 接入计划

本阶段只准备业务接口和接入约定。仓库没有引入 AgentScope、模型密钥或后台执行任务。下一阶段可让 `ledger-plan-agent` 依赖 [ledger-plan-client](../ledger-plan-client/src/main/java/cn/cosx/ledgerplan/client/service)，通过 Dubbo 调用业务服务。模型、用户会话和确认流程留在 agent 模块，账本归属、金额和账户校验仍交给业务服务。

## 调用边界

1. 网关校验登录状态和 `agent:execute`。agent 从可信会话取得 `userId`、权限、时区，拒绝把模型输出的用户 ID、权限、账本归属或请求号当作身份依据。
2. 只注册允许的工具。每次调用都重新检查当前用户的业务权限和待确认操作。来自任务名称、备注和搜索结果的内容只作数据处理。
3. 先把“明天”“晚上七点”等表达转换为明确日期和当地时间。执行写入前展示目标、金额、币种、账户、分类及时间。缺少关键信息时先向用户确认。任务预计花费只保存计划，实际发生后单独确认支出。
4. 业务 RPC 显式接收 `userId`。当前 Dubbo 端口依赖可信调用环境，不能直接暴露给公网或模型。接入前配置服务间身份认证、网络隔离和调用白名单。

## 接口与建议权限

下表是 agent 层应实施的额外限制。当前 RPC 不会替调用方校验网关会话。

| 需求 | Dubbo 契约 | 业务权限与行为 |
| --- | --- | --- |
| 查看日程 | `PlanTaskRpcService.getDay(userId, date, includeExpenses)` | `plan:manage`。只有同时拥有记账权限且需要实际花费时才传 `true` |
| 管理任务 | `PlanTaskRpcService.create / update / setCompleted / delete` | `plan:manage`。完成状态传目标布尔值，删除任务保留流水 |
| 获取账本 | `LedgerRpcService.getOrCreate / list / detail` | `bookkeeping:manage`。每人一本，前两项在首次访问时会初始化账本和系统分类 |
| 选择资金账户和分类 | `AccountRpcService.list`、`CategoryRpcService.tree / list / detail` | `bookkeeping:manage`。归档账户只用于查历史 |
| 新增或调整账户 | `AccountRpcService.create / update` | `bookkeeping:manage`。更名和归档都需要确认 |
| 查询流水 | `TransactionRpcService.pageByLedger / detail` | `bookkeeping:manage`。按 `planTaskId` 查询任务支出。下一页同时提交上页末行的 `lastTransactionTime` 和 `lastTransactionId` |
| 写入流水 | `TransactionRpcService.create / update / delete` | `bookkeeping:manage`。关联任务另需 `plan:manage`，只有支出可以关联 |
| 月度预算 | `BudgetRpcService.getMonth / setLimit / deleteLimit` | 建议同时要求日程和记账权限。月份用 `YearMonth`，支出按流水实际月份统计 |

## 写入与重试

- 一次用户确认对应一份不可变的操作内容和一个 `requestId`。由应用生成并和确认记录一起保存。新建任务、账户、流水在重试时复用同一份内容和请求号，遵循[创建防重约定](../docs/accounting-refactor.md#创建防重)。
- 发生超时或连接中断时保留待确认状态。重新核对后用原请求重试。相同请求号对应的内容发生变化时返回冲突，先核对原记录并重新确认。用户明确要“再记一笔”才创建新操作。
- `IdempotencyRpcService.generate` 仅用于旧版令牌流程。不要把生成令牌注册成模型工具。更新、归档和删除不使用创建回执，结果不明确时先读取当前业务状态，关闭自动写重试。
- 生产数据的更新和删除逐项说明原因与受影响记录，取得用户明确审批后才能执行。审批前、参数改变后、身份变化后都不得继续执行原操作。

## 分阶段验证

先接只读日程和流水，覆盖越权、跨用户 ID、分页和缺少记账权限。第二步接任务创建与勾选，验证日期和时区。最后接需要确认的财务写入，验证响应丢失、多次点击只产生一笔、同金额的两次独立确认可分别入账。

框架侧可参考 [AgentScope Java](https://github.com/agentscope-ai/agentscope-java) 的[权限系统](https://java.agentscope.io/dev/en/docs/building-blocks/permission-system)，分别处理允许、询问和拒绝。
