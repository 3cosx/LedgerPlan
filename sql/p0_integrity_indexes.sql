-- P0 数据完整性与查询索引
-- 适用：MySQL 8.0（生成列与函数索引需要 5.7+，建议 8.0）
-- 执行前请先备份：mysqldump -u root -p ledger_plan > ledger_plan_backup.sql
--
-- 说明：
-- 1. 账本名称唯一：仅约束未删除数据，逻辑删除后名称可复用。
-- 2. 默认账本唯一：每个用户最多一个未删除的默认账本。
-- 3. 流水索引：支撑按账本 + 时间 + id 的复合游标分页。

USE `ledger_plan`;

-- ---------------------------------------------------------------------------
-- 执行前检查：以下查询必须返回空结果，否则先人工清理重复数据
-- ---------------------------------------------------------------------------
SELECT user_id, ledger_name, COUNT(*) AS duplicate_count
FROM ledger
WHERE is_deleted = 0
GROUP BY user_id, ledger_name
HAVING COUNT(*) > 1;

SELECT user_id, COUNT(*) AS default_count
FROM ledger
WHERE is_deleted = 0 AND is_default = 1
GROUP BY user_id
HAVING COUNT(*) > 1;

-- ---------------------------------------------------------------------------
-- 账本名称唯一（未删除数据）
-- ---------------------------------------------------------------------------
ALTER TABLE `ledger`
    ADD COLUMN `active_ledger_name` VARCHAR(64)
        GENERATED ALWAYS AS (IF(`is_deleted` = 0, `ledger_name`, NULL)) STORED
        COMMENT '未删除账本名称，用于唯一索引',
    ADD UNIQUE KEY `uk_ledger_user_active_name` (`user_id`, `active_ledger_name`);

-- ---------------------------------------------------------------------------
-- 默认账本唯一（每个用户最多一个）
-- ---------------------------------------------------------------------------
ALTER TABLE `ledger`
    ADD COLUMN `default_owner` BIGINT
        GENERATED ALWAYS AS (IF(`is_deleted` = 0 AND `is_default` = 1, `user_id`, NULL)) STORED
        COMMENT '默认账本归属用户，用于唯一索引',
    ADD UNIQUE KEY `uk_ledger_user_default` (`default_owner`);

-- ---------------------------------------------------------------------------
-- 账本列表索引
-- ---------------------------------------------------------------------------
ALTER TABLE `ledger`
    ADD INDEX `idx_ledger_user_list` (`user_id`, `is_deleted`, `is_default`, `created_at`);

-- ---------------------------------------------------------------------------
-- 流水复合游标索引
-- ---------------------------------------------------------------------------
ALTER TABLE `transaction`
    ADD INDEX `idx_tx_ledger_time` (`ledger_id`, `is_deleted`, `transaction_time`, `id`),
    ADD INDEX `idx_tx_ledger_category_time` (`ledger_id`, `category_id`, `is_deleted`, `transaction_time`);
