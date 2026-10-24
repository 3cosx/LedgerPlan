-- 账本归档：有流水的账本先归档，归档后才允许逻辑删除。
-- 已存在的库执行本脚本；新环境直接使用 business_schema.sql。

USE `ledger_plan`;

ALTER TABLE `ledger`
    ADD COLUMN `is_archived` TINYINT NOT NULL DEFAULT 0 COMMENT '是否归档：0 否，1 是' AFTER `is_default`,
    ADD COLUMN `archived_at` DATETIME DEFAULT NULL COMMENT '归档时间' AFTER `is_archived`;

ALTER TABLE `ledger`
    DROP INDEX `idx_ledger_user_list`,
    ADD INDEX `idx_ledger_user_list` (`user_id`, `is_deleted`, `is_archived`, `is_default`, `created_at`);
