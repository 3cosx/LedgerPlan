-- 有新版业务库时先执行此脚本再发布服务。无需迁移存量流水。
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
