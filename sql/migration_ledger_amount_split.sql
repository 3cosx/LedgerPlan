-- 账本金额拆分：单个 total_amount -> 转入金额 total_in_amount + 支出金额 total_out_amount
-- 适用场景：已存在 ledger 表（历史库）的升级；新库直接按新结构建表即可。
--
-- 执行前请先备份：mysqldump -u root -p ledger_plan ledger > ledger_backup.sql
-- 历史数据无法区分「转入」和「支出」，这里按原结余回填：正数计入转入，负数取绝对值计入支出，
-- 执行后如与真实流水不符，可用交易表重算后修正。

USE `ledger_plan`;

ALTER TABLE `ledger`
    ADD COLUMN `total_in_amount`  DECIMAL(18, 2) NOT NULL DEFAULT 0.00 COMMENT '转入金额合计' AFTER `currency`,
    ADD COLUMN `total_out_amount` DECIMAL(18, 2) NOT NULL DEFAULT 0.00 COMMENT '支出金额合计' AFTER `total_in_amount`;

UPDATE `ledger`
SET `total_in_amount`  = GREATEST(COALESCE(`total_amount`, 0), 0),
    `total_out_amount` = ABS(LEAST(COALESCE(`total_amount`, 0), 0));

-- 旧列已无代码引用，确认后执行（不可回滚）
ALTER TABLE `ledger`
    DROP COLUMN `total_amount`;
