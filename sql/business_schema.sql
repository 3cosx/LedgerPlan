-- LedgerPlan 新版业务库。用户与权限由 sql/schema.sql 单独初始化。
--
-- 注意：`transaction` 是 MySQL 关键字，统一使用反引号转义。

CREATE DATABASE IF NOT EXISTS `ledger_plan_v2`
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_general_ci;
USE `ledger_plan_v2`;

CREATE TABLE IF NOT EXISTS `create_receipt`
(
    `user_id`      BIGINT NOT NULL,
    `operation`    VARCHAR(24) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    `request_id`   VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL,
    `request_hash` BINARY(32) NOT NULL,
    `result_id`    BIGINT DEFAULT NULL COMMENT '同一事务内回填的业务主键',
    `created_at`   DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`user_id`, `operation`, `request_id`)
) ENGINE = InnoDB COMMENT ='创建请求回执，删除业务记录后仍防止重复创建';

CREATE TABLE IF NOT EXISTS `ledger`
(
    `id`                BIGINT AUTO_INCREMENT COMMENT '主键',
    `user_id`           BIGINT         NOT NULL COMMENT '归属用户',
    `ledger_name`       VARCHAR(64)    NOT NULL COMMENT '账本名称',
    `icon`              VARCHAR(64)             DEFAULT NULL COMMENT '图标',
    `description`       VARCHAR(255)            DEFAULT NULL COMMENT '描述',
    `currency`          VARCHAR(16)    NOT NULL DEFAULT 'CNY' COMMENT '货币',
    `create_by`         BIGINT                  DEFAULT NULL COMMENT '创建人',
    `update_by`         BIGINT                  DEFAULT NULL COMMENT '更新人',
    `version`           INT            NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `created_at`        DATETIME                DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME                DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_ledger_user` (`user_id`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='账本';

CREATE TABLE IF NOT EXISTS `category`
(
    `id`            BIGINT AUTO_INCREMENT COMMENT '主键',
    `ledger_id`     BIGINT       NOT NULL COMMENT '归属账本',
    `parent_id`     BIGINT                DEFAULT NULL COMMENT '父分类，一级分类为空',
    `category_name` VARCHAR(64)  NOT NULL COMMENT '分类名称',
    `icon`          VARCHAR(64)           DEFAULT NULL COMMENT '图标',
    `type`          TINYINT      NOT NULL COMMENT '1 收入，2 支出',
    `is_system`     TINYINT      NOT NULL DEFAULT 0 COMMENT '0 自定义，1 系统默认',
    `sort`          INT          NOT NULL DEFAULT 0 COMMENT '排序',
    `create_by`     BIGINT                DEFAULT NULL COMMENT '创建人',
    `update_by`     BIGINT                DEFAULT NULL COMMENT '更新人',
    `version`       INT          NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `created_at`    DATETIME              DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`    DATETIME              DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `is_deleted`    TINYINT      NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否，1 是',
    `sibling_parent_id` BIGINT GENERATED ALWAYS AS (IFNULL(`parent_id`, 0)) VIRTUAL,
    `active_category_name` VARCHAR(64)
        GENERATED ALWAYS AS (IF(`is_deleted` = 0, `category_name`, NULL)) VIRTUAL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_category_ledger_id` (`ledger_id`, `id`),
    UNIQUE KEY `uk_category_active_sibling` (`ledger_id`, `type`, `sibling_parent_id`, `active_category_name`),
    KEY `idx_category_ledger` (`ledger_id`, `is_deleted`, `type`, `sort`),
    CONSTRAINT `fk_category_ledger` FOREIGN KEY (`ledger_id`) REFERENCES `ledger` (`id`),
    CONSTRAINT `fk_category_parent` FOREIGN KEY (`ledger_id`, `parent_id`) REFERENCES `category` (`ledger_id`, `id`),
    CONSTRAINT `ck_category_type` CHECK (`type` IN (1, 2))
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='收支分类';

CREATE TABLE IF NOT EXISTS `account`
(
    `id` BIGINT AUTO_INCREMENT,
    `ledger_id` BIGINT NOT NULL,
    `account_name` VARCHAR(64) NOT NULL,
    `type` TINYINT NOT NULL COMMENT '1 现金，2 储蓄卡，3 信用卡，4 支付宝，5 微信',
    `is_archived` TINYINT NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_account_ledger_id` (`ledger_id`, `id`),
    UNIQUE KEY `uk_account_ledger_name` (`ledger_id`, `account_name`),
    CONSTRAINT `fk_account_ledger` FOREIGN KEY (`ledger_id`) REFERENCES `ledger` (`id`),
    CONSTRAINT `ck_account_type` CHECK (`type` IN (1, 2, 3, 4, 5)),
    CONSTRAINT `ck_account_archived` CHECK (`is_archived` IN (0, 1))
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT ='资金账户';

CREATE TABLE IF NOT EXISTS `plan_task`
(
    `id`             BIGINT AUTO_INCREMENT,
    `user_id`        BIGINT         NOT NULL,
    `title`          VARCHAR(120)   NOT NULL,
    `planned_date`   DATE           NOT NULL,
    `start_time`     TIME                    DEFAULT NULL,
    `location`       VARCHAR(255)            DEFAULT NULL,
    `estimated_cost` DECIMAL(18, 2)          DEFAULT NULL,
    `currency`       CHAR(3)                 DEFAULT NULL,
    `completed`      TINYINT        NOT NULL DEFAULT 0,
    `is_deleted`     TINYINT        NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_plan_task_day` (`user_id`, `planned_date`, `is_deleted`),
    CONSTRAINT `ck_plan_task_estimate` CHECK (
        (`estimated_cost` IS NULL AND `currency` IS NULL)
        OR (`estimated_cost` IS NOT NULL AND `estimated_cost` >= 0 AND `currency` IS NOT NULL)
    )
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_general_ci COMMENT ='日程任务';

CREATE TABLE IF NOT EXISTS `transaction`
(
    `id`               BIGINT AUTO_INCREMENT COMMENT '主键',
    `ledger_id`        BIGINT         NOT NULL COMMENT '归属账本',
    `plan_task_id`     BIGINT                  DEFAULT NULL COMMENT '关联日程任务',
    `category_id`      BIGINT                  DEFAULT NULL COMMENT '分类',
    `source_account_id` BIGINT                 DEFAULT NULL COMMENT '转出账户',
    `destination_account_id` BIGINT            DEFAULT NULL COMMENT '转入账户',
    `type`             TINYINT        NOT NULL COMMENT '1 收入，2 支出，3 转账',
    `amount`           DECIMAL(18, 2) NOT NULL COMMENT '金额',
    `transaction_time` DATETIME       NOT NULL COMMENT '交易时间',
    `remark`           VARCHAR(500)            DEFAULT NULL COMMENT '备注',
    `tags`             VARCHAR(255)            DEFAULT NULL COMMENT '逗号分隔标签',
    `attach_url`       VARCHAR(500)            DEFAULT NULL COMMENT '附件地址',
    `create_by`        BIGINT                  DEFAULT NULL COMMENT '创建人',
    `update_by`        BIGINT                  DEFAULT NULL COMMENT '更新人',
    `version`          INT            NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `created_at`       DATETIME                DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`       DATETIME                DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `is_deleted`       TINYINT        NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否，1 是',
    PRIMARY KEY (`id`),
    KEY `idx_tx_task` (`plan_task_id`, `ledger_id`, `is_deleted`, `transaction_time`, `id`),
    CONSTRAINT `fk_tx_task` FOREIGN KEY (`plan_task_id`) REFERENCES `plan_task` (`id`),
    CONSTRAINT `ck_tx_task_expense` CHECK (`plan_task_id` IS NULL OR `type` = 2),
    KEY `idx_tx_ledger_time` (`ledger_id`, `is_deleted`, `transaction_time`, `id`),
    KEY `idx_tx_ledger_category_time` (`ledger_id`, `category_id`, `is_deleted`, `transaction_time`),
    KEY `idx_tx_source` (`ledger_id`, `source_account_id`, `is_deleted`),
    KEY `idx_tx_destination` (`ledger_id`, `destination_account_id`, `is_deleted`),
    CONSTRAINT `fk_tx_ledger` FOREIGN KEY (`ledger_id`) REFERENCES `ledger` (`id`),
    CONSTRAINT `fk_tx_category` FOREIGN KEY (`ledger_id`, `category_id`) REFERENCES `category` (`ledger_id`, `id`),
    CONSTRAINT `fk_tx_source` FOREIGN KEY (`ledger_id`, `source_account_id`) REFERENCES `account` (`ledger_id`, `id`),
    CONSTRAINT `fk_tx_destination` FOREIGN KEY (`ledger_id`, `destination_account_id`) REFERENCES `account` (`ledger_id`, `id`),
    CONSTRAINT `ck_tx_amount` CHECK (`amount` > 0),
    CONSTRAINT `ck_tx_accounts` CHECK (
        (`type` = 1 AND `category_id` IS NOT NULL AND `source_account_id` IS NULL AND `destination_account_id` IS NOT NULL)
        OR (`type` = 2 AND `category_id` IS NOT NULL AND `source_account_id` IS NOT NULL AND `destination_account_id` IS NULL)
        OR (`type` = 3 AND `category_id` IS NULL AND `source_account_id` IS NOT NULL AND `destination_account_id` IS NOT NULL
            AND `source_account_id` <> `destination_account_id`)
    )
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='交易流水';

CREATE TABLE IF NOT EXISTS `monthly_category_budget`
(
    `ledger_id`    BIGINT         NOT NULL COMMENT '归属账本',
    `budget_month` DATE           NOT NULL COMMENT '预算月份的第一天',
    `category_id`  BIGINT         NOT NULL COMMENT '支出分类',
    `limit_amount` DECIMAL(18, 2) NOT NULL COMMENT '支出限额',
    PRIMARY KEY (`ledger_id`, `budget_month`, `category_id`),
    CONSTRAINT `fk_budget_category` FOREIGN KEY (`ledger_id`, `category_id`) REFERENCES `category` (`ledger_id`, `id`),
    CONSTRAINT `ck_budget_limit` CHECK (`limit_amount` > 0),
    CONSTRAINT `ck_budget_month` CHECK (DAYOFMONTH(`budget_month`) = 1)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='月度分类预算';

CREATE OR REPLACE VIEW `account_entry` AS
SELECT `id` AS `transaction_id`, `ledger_id`, `source_account_id` AS `account_id`, -`amount` AS `signed_amount`
FROM `transaction`
WHERE `is_deleted` = 0 AND `source_account_id` IS NOT NULL
UNION ALL
SELECT `id`, `ledger_id`, `destination_account_id`, `amount`
FROM `transaction`
WHERE `is_deleted` = 0 AND `destination_account_id` IS NOT NULL;
