package com.quantumtrade.market.adapter.clickhouse;

import com.quantumtrade.market.config.ClickHouseProperties;
import com.quantumtrade.market.domain.MarketBar;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.Timestamp;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * ClickHouse market_bar 表 batch upsert (ReplacingMergeTree 引擎层去重)。
 *
 * <p>引擎按 (symbol, interval_unit, ts) 主键去重，按 ingest_at 取最新版本。
 * 应用层无需 select-then-insert，直接 INSERT 即可幂等。
 */
@Repository
public class MarketBarRepository {

    private static final String INSERT_SQL = """
            INSERT INTO qt.market_bar
                (symbol, market, interval_unit, ts, open, high, low, close,
                 volume, amount, suspended, daily_limit, source, ingest_at)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?)
            """;

    private final JdbcTemplate jdbc;
    private final int batchSize;

    public MarketBarRepository(
            @Qualifier("clickhouseJdbcTemplate") JdbcTemplate jdbc,
            ClickHouseProperties props) {
        this.jdbc = Objects.requireNonNull(jdbc);
        this.batchSize = props.batchSize();
    }

    /**
     * 批量插入。size > batchSize 时按 batch 切片。
     *
     * @return 实际插入行数（ClickHouse 不返回真实 upsert/replace 数量，这里只返回投递数）
     */
    public int insertBatch(List<MarketBar> bars) {
        if (bars == null || bars.isEmpty()) {
            return 0;
        }
        int total = 0;
        for (int from = 0; from < bars.size(); from += batchSize) {
            int to = Math.min(from + batchSize, bars.size());
            List<MarketBar> chunk = bars.subList(from, to);
            jdbc.batchUpdate(INSERT_SQL, new BatchSetter(chunk));
            total += chunk.size();
        }
        return total;
    }

    private static final class BatchSetter implements BatchPreparedStatementSetter {
        private final List<MarketBar> chunk;

        BatchSetter(List<MarketBar> chunk) {
            this.chunk = chunk;
        }

        @Override
        public void setValues(PreparedStatement ps, int i) throws java.sql.SQLException {
            MarketBar b = chunk.get(i);
            ps.setString(1, b.symbol());
            ps.setString(2, b.market().name());
            ps.setString(3, b.interval().code());
            ps.setTimestamp(4, Timestamp.from(b.ts()));
            ps.setBigDecimal(5, b.open().value());
            ps.setBigDecimal(6, b.high().value());
            ps.setBigDecimal(7, b.low().value());
            ps.setBigDecimal(8, b.close().value());
            ps.setLong(9, b.volume());
            ps.setBigDecimal(10, normalizeAmount(b.amount()));
            ps.setByte(11, (byte) (b.suspended() ? 1 : 0));
            ps.setByte(12, (byte) b.dailyLimit());
            ps.setString(13, b.source());
            ps.setTimestamp(14, Timestamp.from(b.ingestAt()));
        }

        @Override
        public int getBatchSize() {
            return chunk.size();
        }

        private static BigDecimal normalizeAmount(BigDecimal v) {
            if (v == null) {
                return BigDecimal.ZERO.setScale(4, java.math.RoundingMode.HALF_UP);
            }
            return v.setScale(4, java.math.RoundingMode.HALF_UP);
        }
    }
}
