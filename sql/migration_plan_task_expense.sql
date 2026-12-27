-- 仅供已建有 plan_task 的新版业务库执行一次，空库直接使用 business_schema.sql。
-- 历史流水保持独立，不根据备注猜测任务。
USE `ledger_plan_v2`;

ALTER TABLE `transaction`
    ADD COLUMN `plan_task_id`     BIGINT                  DEFAULT NULL COMMENT '关联日程任务' AFTER `ledger_id`,
    ADD KEY `idx_tx_task` (`plan_task_id`, `ledger_id`, `is_deleted`, `transaction_time`, `id`),
    ADD CONSTRAINT `fk_tx_task` FOREIGN KEY (`plan_task_id`) REFERENCES `plan_task` (`id`),
    ADD CONSTRAINT `ck_tx_task_expense` CHECK (`plan_task_id` IS NULL OR `type` = 2);
