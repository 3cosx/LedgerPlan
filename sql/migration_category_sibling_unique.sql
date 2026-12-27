-- 仅用于已有业务库。新库使用 business_schema.sql。
USE `ledger_plan_v2`;

-- 检查结果应为空。有重名时，ALTER 会整体失败并保留现有分类。
SELECT ledger_id, type, parent_id, category_name, COUNT(*) AS duplicate_count
FROM category
WHERE is_deleted = 0
GROUP BY ledger_id, type, parent_id, category_name
HAVING COUNT(*) > 1;

ALTER TABLE `category`
    ADD COLUMN `sibling_parent_id` BIGINT GENERATED ALWAYS AS (IFNULL(`parent_id`, 0)) VIRTUAL,
    ADD COLUMN `active_category_name` VARCHAR(64)
        GENERATED ALWAYS AS (IF(`is_deleted` = 0, `category_name`, NULL)) VIRTUAL,
    ADD UNIQUE KEY `uk_category_active_sibling`
        (`ledger_id`, `type`, `sibling_parent_id`, `active_category_name`);
