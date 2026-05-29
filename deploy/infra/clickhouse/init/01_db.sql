-- ClickHouse 初始化：行情列存库 + 因子值时序表占位
-- 真实表结构由 qt-market-data-service / qt-factor-service 通过 migration 工具管理

CREATE DATABASE IF NOT EXISTS qt;

-- 行情 K 线：分区 by 月，主键 (symbol, ts)
CREATE TABLE IF NOT EXISTS qt.market_bar
(
    symbol         LowCardinality(String),
    market         LowCardinality(String),
    interval_unit  LowCardinality(String),   -- 1m/5m/15m/30m/60m/1d
    ts             DateTime64(3, 'Asia/Shanghai'),
    open           Decimal(20, 4),
    high           Decimal(20, 4),
    low            Decimal(20, 4),
    close          Decimal(20, 4),
    volume         UInt64,
    amount         Decimal(20, 4),
    suspended      UInt8,
    daily_limit    Int8,
    source         LowCardinality(String),
    ingest_at      DateTime64(3, 'Asia/Shanghai')
) ENGINE = ReplacingMergeTree(ingest_at)
PARTITION BY toYYYYMM(ts)
ORDER BY (symbol, interval_unit, ts)
SETTINGS index_granularity = 8192;

-- 因子值时序：分区 by 月，主键 (factor_id, factor_version, symbol, as_of)
CREATE TABLE IF NOT EXISTS qt.factor_value
(
    factor_id       LowCardinality(String),
    factor_version  LowCardinality(String),
    symbol          LowCardinality(String),
    market          LowCardinality(String),
    as_of           DateTime64(3, 'Asia/Shanghai'),
    value           Nullable(Decimal(20, 6)),
    null_reason     LowCardinality(String) DEFAULT '',
    compute_at      DateTime64(3, 'Asia/Shanghai')
) ENGINE = ReplacingMergeTree(compute_at)
PARTITION BY toYYYYMM(as_of)
ORDER BY (factor_id, factor_version, symbol, as_of);
