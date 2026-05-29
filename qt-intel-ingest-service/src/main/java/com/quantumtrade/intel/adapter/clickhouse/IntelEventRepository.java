package com.quantumtrade.intel.adapter.clickhouse;

import com.quantumtrade.intel.domain.IntelEvent;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * ClickHouse intel_event 表读写。
 * 表使用 ReplacingMergeTree，按 (event_id) 主键幂等。
 */
@Repository
public class IntelEventRepository {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final JdbcTemplate jdbc;

    public IntelEventRepository(JdbcTemplate clickHouseJdbcTemplate) {
        this.jdbc = clickHouseJdbcTemplate;
    }

    /** 批量插入情报事件 */
    public int insertBatch(List<IntelEvent> events) {
        if (events.isEmpty()) return 0;
        String sql = """
                INSERT INTO qt.intel_event
                (event_id, category, source, occur_epoch_ms, observable_epoch_ms,
                 related_symbols, title, summary, content_ref, tags, dedup_hash, ingest_epoch_ms, ts)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """;
        jdbc.batchUpdate(sql, new BatchPreparedStatementSetter() {
            @Override
            public void setValues(PreparedStatement ps, int i) throws SQLException {
                IntelEvent e = events.get(i);
                ps.setString(1, e.eventId());
                ps.setString(2, e.category().name());
                ps.setString(3, e.source());
                if (e.occurEpochMs() != null) ps.setLong(4, e.occurEpochMs());
                else ps.setNull(4, java.sql.Types.BIGINT);
                ps.setLong(5, e.observableEpochMs());
                ps.setString(6, String.join(",", e.relatedSymbols()));
                ps.setString(7, e.title());
                ps.setString(8, e.summary());
                ps.setString(9, e.contentRef());
                ps.setString(10, e.tags().isEmpty() ? "{}" : e.tags().toString());
                ps.setString(11, e.dedupHash());
                ps.setLong(12, e.ingestEpochMs());
                ps.setLong(13, e.ingestEpochMs());
            }
            @Override
            public int getBatchSize() { return events.size(); }
        });
        return events.size();
    }

    /** 按 symbol + 日期查询 */
    public List<IntelEvent> queryBySymbol(String symbol, LocalDate date) {
        long startMs = date.atStartOfDay(SHANGHAI).toInstant().toEpochMilli();
        long endMs = date.plusDays(1).atStartOfDay(SHANGHAI).toInstant().toEpochMilli();
        String sql = """
                SELECT event_id, category, source, occur_epoch_ms, observable_epoch_ms,
                       related_symbols, title, summary, content_ref, tags, dedup_hash, ingest_epoch_ms
                FROM qt.intel_event FINAL
                WHERE has(related_symbols, ?)
                  AND observable_epoch_ms >= ?
                  AND observable_epoch_ms < ?
                ORDER BY observable_epoch_ms DESC
                LIMIT 100
                """;
        return jdbc.query(sql, (rs, rowNum) -> {
            List<String> symbols = List.of(rs.getString("related_symbols").split(","));
            return new IntelEvent(
                    rs.getString("event_id"),
                    IntelEvent.Category.valueOf(rs.getString("category")),
                    rs.getString("source"),
                    rs.getLong("occur_epoch_ms"),
                    rs.getLong("observable_epoch_ms"),
                    symbols,
                    rs.getString("title"),
                    rs.getString("summary"),
                    rs.getString("content_ref"),
                    java.util.Map.of(),
                    rs.getString("dedup_hash"),
                    rs.getLong("ingest_epoch_ms")
            );
        }, symbol, startMs, endMs);
    }
}
