# 日程任务规划

任务按用户和计划日期管理。每项任务有标题，可以补充开始时间、地点和预计花费。地点由用户填写，例如公司食堂或医院。日程按时间排列，未指定时间的任务排在最后。任务完成后保留在当天日程中，也可以重新标为待做。

日程汇总各币种的已填写预计金额，完成的任务仍计入当天计划。实际支出通过记账接口录入。

任务的日期和完成状态参考 Vikunja 与 Taskwarrior 的模型。 [Vikunja 任务模型](https://github.com/go-vikunja/vikunja/blob/main/pkg/models/tasks.go) · [Taskwarrior 任务格式](https://github.com/GothenburgBitFactory/taskwarrior/blob/develop/doc/devel/rfcs/task.md)

## 接口

网关使用现有的 `plan:manage` 权限。查询和写入以登录用户为准。

| 请求 | 行为 |
| --- | --- |
| `GET /plan/tasks?date=2026-12-12` | 查询指定日期，返回 `date`、`tasks`、按币种分组的 `estimatedTotals` 和实际支出 `expenses` |
| `POST /plan/tasks` | 新建待做任务，建议传 `Idempotency-Key` |
| `PUT /plan/tasks/{taskId}` | 更新任务或改期，提交任务详情。省略可选字段会清空相应值 |
| `PATCH /plan/tasks/{taskId}/completion` | 提交 `{"completed":true}` 标记完成，`false` 恢复待做 |
| `DELETE /plan/tasks/{taskId}` | 删除任务 |

新建和更新的请求体示例。

```json
{
  "title": "午餐",
  "plannedDate": "2026-12-12",
  "startTime": "12:00",
  "location": "公司食堂",
  "estimatedCost": 25.00,
  "currency": "CNY"
}
```

标题和日期必填。填写预计花费时，同时提交币种。查询今天和明天时，客户端分别传入各自对应的日期。

## 记录任务实际支出

在 `POST /transaction/createTransaction` 的 `transaction` 内传 `planTaskId`，同时携带 [Idempotency-Key](accounting-refactor.md#创建防重)。只有本人任务可以关联本人账本的支出。此操作要求 `plan:manage` 和 `bookkeeping:manage` 两项权限。任务完成与记账是独立操作。

有记账权限时，`expenses` 每项包含 `taskId`、`actualCost`、`currency` 和 `transactionCount`。同一任务允许多笔实际支出，按关联任务汇总全部有效流水，包括跨日期的支出。没有记账权限时返回空数组。日程日期采用任务的计划日期，预算月份取交易发生时间。不同币种不自动折算。

可在 `POST /transaction/listTransactionByLeger` 的单条查询条件中指定 `planTaskId`。修改或删除流水后，重新读取日程得到新的实付金额。删除任务只移除日程项，已入账的流水继续保留。

## 建表

新业务库使用 [建库脚本](../sql/business_schema.sql)。升级已有新版业务库时，先核对是否已存在 `plan_task`。缺少时先执行 [日程任务迁移脚本](../sql/migration_plan_task.sql)，再按[升级说明](accounting-refactor.md#初始化新版业务库)添加任务关联列和创建回执表。
