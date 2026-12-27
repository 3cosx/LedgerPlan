-- 为已有业务库添加日程任务。新库使用 business_schema.sql。
USE `ledger_plan_v2`;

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
