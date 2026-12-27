-- 仅用于现有多账本版 ledger_plan_v2。新库使用 business_schema.sql。
-- 检查查询返回记录时，先处理对应账本。ALTER 会在冲突时整体失败。
USE `ledger_plan_v2`;

SELECT user_id, COUNT(*) AS ledger_count
FROM ledger
GROUP BY user_id
HAVING COUNT(*) > 1;

SELECT id, user_id, is_archived, is_deleted
FROM ledger
WHERE is_archived <> 0 OR is_deleted <> 0;

ALTER TABLE `ledger`
    ADD UNIQUE KEY `uk_ledger_user` (`user_id`),
    ADD CONSTRAINT `ck_ledger_active` CHECK (`is_archived` = 0 AND `is_deleted` = 0);
