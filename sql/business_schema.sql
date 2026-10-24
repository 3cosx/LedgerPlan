-- LedgerPlan 业务库表结构（ledger / category / transaction）
-- 适用：新环境初始化；已存在的库请执行 p0_integrity_indexes.sql 做增量升级。
--
-- 注意：`transaction` 是 MySQL 关键字，统一使用反引号转义。

USE `ledger_plan`;

CREATE TABLE IF NOT EXISTS `ledger`
(
    `id`                BIGINT AUTO_INCREMENT COMMENT '主键',
    `user_id`           BIGINT         NOT NULL COMMENT '归属用户',
    `ledger_name`       VARCHAR(64)    NOT NULL COMMENT '账本名称',
    `icon`              VARCHAR(64)             DEFAULT NULL COMMENT '图标',
    `description`       VARCHAR(255)            DEFAULT NULL COMMENT '描述',
    `currency`          VARCHAR(16)    NOT NULL DEFAULT 'CNY' COMMENT '货币',
    `total_in_amount`   DECIMAL(18, 2) NOT NULL DEFAULT 0.00 COMMENT '转入金额合计',
    `total_out_amount`  DECIMAL(18, 2) NOT NULL DEFAULT 0.00 COMMENT '支出金额合计',
    `is_default`        TINYINT        NOT NULL DEFAULT 0 COMMENT '是否默认账本：0 否，1 是',
    `is_archived`       TINYINT        NOT NULL DEFAULT 0 COMMENT '是否归档：0 否，1 是',
    `archived_at`       DATETIME                DEFAULT NULL COMMENT '归档时间',
    `create_by`         BIGINT                  DEFAULT NULL COMMENT '创建人',
    `update_by`         BIGINT                  DEFAULT NULL COMMENT '更新人',
    `version`           INT            NOT NULL DEFAULT 0 COMMENT '乐观锁版本',
    `created_at`        DATETIME                DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
    `updated_at`        DATETIME                DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
    `is_deleted`        TINYINT        NOT NULL DEFAULT 0 COMMENT '逻辑删除：0 否，1 是',
    `active_ledger_name` VARCHAR(64)
        GENERATED ALWAYS AS (IF(`is_deleted` = 0, `ledger_name`, NULL)) STORED
        COMMENT '未删除账本名称，用于唯一索引',
    `default_owner`     BIGINT
        GENERATED ALWAYS AS (IF(`is_deleted` = 0 AND `is_default` = 1, `user_id`, NULL)) STORED
        COMMENT '默认账本归属用户，用于唯一索引',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_ledger_user_active_name` (`user_id`, `active_ledger_name`),
    UNIQUE KEY `uk_ledger_user_default` (`default_owner`),
    KEY `idx_ledger_user_list` (`user_id`, `is_deleted`, `is_archived`, `is_default`, `created_at`)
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
    PRIMARY KEY (`id`),
    KEY `idx_category_ledger` (`ledger_id`, `is_deleted`, `type`, `sort`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='收支分类';

CREATE TABLE IF NOT EXISTS `transaction`
(
    `id`               BIGINT AUTO_INCREMENT COMMENT '主键',
    `ledger_id`        BIGINT         NOT NULL COMMENT '归属账本',
    `category_id`      BIGINT                  DEFAULT NULL COMMENT '分类',
    `pay_channel`      TINYINT        NOT NULL COMMENT '支付渠道',
    `type`             TINYINT        NOT NULL COMMENT '1 收入，2 支出',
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
    KEY `idx_tx_ledger_time` (`ledger_id`, `is_deleted`, `transaction_time`, `id`),
    KEY `idx_tx_ledger_category_time` (`ledger_id`, `category_id`, `is_deleted`, `transaction_time`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_general_ci COMMENT ='交易流水';
