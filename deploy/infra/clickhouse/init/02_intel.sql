-- 情报事件表 (ReplacingMergeTree)
-- 按 (event_id) 主键幂等，按月分区
CREATE TABLE IF NOT EXISTS qt.intel_event
(
    event_id           String,
    category           String COMMENT 'ANNOUNCEMENT/NEWS/RESEARCH_REPORT/...',
    source             String COMMENT 'eastmoney/sina/cninfo',
    occur_epoch_ms     Nullable(Int64) COMMENT '事件发生时间',
    observable_epoch_ms Int64 COMMENT 'PIT 可观测时间',
    related_symbols    String COMMENT '关联股票代码，逗号分隔',
    title              String,
    summary            Nullable(String),
    content_ref        Nullable(String) COMMENT 'MinIO 路径或外部 URL',
    tags               String COMMENT 'JSON 格式标签',
    dedup_hash         String COMMENT '去重哈希',
    ingest_epoch_ms    Int64 COMMENT '采集时间',
    ts                 DateTime64(3, 'Asia/Shanghai') COMMENT 'ClickHouse 写入时间'
)
ENGINE = ReplacingMergeTree()
PARTITION BY toYYYYMM(toDate(ts / 1000, 'Asia/Shanghai'))
ORDER BY (event_id)
SETTINGS index_granularity = 8192;
