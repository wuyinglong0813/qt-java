-- ============================================================
-- QuantumTrade 开发期 MySQL 初始化（仅本机开发）
-- 仅创建库与基础表结构占位；MVP 阶段表结构由各服务 Flyway 管理
-- 业务表禁止使用 SELECT *；金额一律 DECIMAL(20,4)；价格 DECIMAL(20,4)；因子 DECIMAL(20,6)
-- ============================================================

CREATE DATABASE IF NOT EXISTS quantumtrade
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;

USE quantumtrade;

-- 用户与权限（开发期最大化便利）
CREATE USER IF NOT EXISTS 'qt'@'%' IDENTIFIED BY 'qt_pass_dev_only';
GRANT ALL PRIVILEGES ON quantumtrade.* TO 'qt'@'%';
FLUSH PRIVILEGES;

-- ------------------------------------------------------------
-- 信号存储（占位，MVP 阶段补完整索引与分区）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_signal (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    signal_id       VARCHAR(64)     NOT NULL COMMENT '信号唯一 id（业务键）',
    as_of_epoch_ms  BIGINT          NOT NULL COMMENT 'PIT 时间 UTC epoch ms',
    symbol          VARCHAR(16)     NOT NULL,
    market          VARCHAR(4)      NOT NULL COMMENT 'SH/SZ/BJ',
    strategy_id     VARCHAR(64)     NOT NULL,
    strategy_version VARCHAR(32)    NOT NULL,
    model_id        VARCHAR(64)              DEFAULT NULL,
    model_version   VARCHAR(32)              DEFAULT NULL,
    probability     DECIMAL(10,6)   NOT NULL,
    confidence      DECIMAL(10,6)   NOT NULL,
    horizon         VARCHAR(16)     NOT NULL,
    risk_level      VARCHAR(16)     NOT NULL,
    disclaimer      VARCHAR(256)    NOT NULL COMMENT '强制不为空',
    created_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    UNIQUE KEY uk_signal_id (signal_id),
    KEY idx_asof_symbol (as_of_epoch_ms, symbol),
    KEY idx_strategy (strategy_id, strategy_version)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='候选信号存储（不含买卖指令，仅辅助研究输出）';

-- ------------------------------------------------------------
-- 审计日志（接口调用 / 配置变更 / 实盘开关变更）
-- ------------------------------------------------------------
CREATE TABLE IF NOT EXISTS t_audit_log (
    id              BIGINT UNSIGNED NOT NULL AUTO_INCREMENT,
    trace_id        VARCHAR(64)     NOT NULL,
    actor           VARCHAR(64)     NOT NULL COMMENT '操作主体（用户 / 服务名）',
    action          VARCHAR(64)     NOT NULL COMMENT '动作枚举：CONFIG_CHANGE/LIVE_TRADE_TOGGLE/...',
    target          VARCHAR(128)    NOT NULL COMMENT '操作对象（资源标识）',
    before_snapshot JSON                     DEFAULT NULL,
    after_snapshot  JSON                     DEFAULT NULL,
    result          VARCHAR(16)     NOT NULL COMMENT 'SUCCESS/FAILED',
    detail          VARCHAR(512)             DEFAULT NULL,
    created_at      DATETIME(3)     NOT NULL DEFAULT CURRENT_TIMESTAMP(3),
    PRIMARY KEY (id),
    KEY idx_trace (trace_id),
    KEY idx_actor_action (actor, action, created_at)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci
  COMMENT='审计日志：合规追溯依据，禁止物理删除';

-- ------------------------------------------------------------
-- XXL-JOB 占位库（如未启用 XXL-JOB 可忽略）
-- ------------------------------------------------------------
CREATE DATABASE IF NOT EXISTS xxl_job
    DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
GRANT ALL PRIVILEGES ON xxl_job.* TO 'qt'@'%';
FLUSH PRIVILEGES;
