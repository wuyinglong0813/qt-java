package com.quantumtrade.factor.adapter.clickhouse;

import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.HistoricalBar;
import com.quantumtrade.factor.domain.MarketBarLoader;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/**
 * 从 ClickHouse {@code qt.market_bar} 读取历史 K 线（PIT 强制）。
 *
 * <p>SQL 关键点：
 * <ul>
 *   <li>{@code FINAL}：触发 ReplacingMergeTree 合并，确保读到去重后的最新版本</li>
 *   <li>{@code WHERE ts <= ?}：PIT 边界（含 T 日收盘后的数据）</li>
 *   <li>{@code ORDER BY ts DESC LIMIT ?}：取最新 N 条，再在 Java 侧 reverse 为升序</li>
 *   <li>不读 tick/分钟级别，固定 {@code interval='1D'}</li>
 * </ul>
 */
@Repository
public class ClickHouseMarketBarLoader implements MarketBarLoader {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    /**
     * SQL 设计要点：
     * - 用 {@code toDateTime(?, 'Asia/Shanghai')} 把字符串 'YYYY-MM-DD HH:MM:SS' 显式转 DateTime，
     *   规避 ClickHouse JDBC 在 SELECT 拼接 Timestamp 时生成 ".0" 引发 SYNTAX_ERROR 的已知问题。
     * - {@code FINAL} 触发 ReplacingMergeTree 合并，读到去重后的最新版本。
     */
    private static final String SQL_LOAD_ONE = """
            SELECT symbol, ts, open, high, low, close, volume, amount, suspended
            FROM qt.market_bar FINAL
            WHERE symbol = ?
              AND interval_unit = '1d'
              AND ts <= toDateTime(?, 'Asia/Shanghai')
            ORDER BY ts DESC
            LIMIT ?
            """;

    private static final String SQL_LIST_SYMBOLS_ON_DATE = """
            SELECT DISTINCT symbol
            FROM qt.market_bar
            WHERE interval_unit = '1d'
              AND toDate(ts, 'Asia/Shanghai') = toDate(?, 'Asia/Shanghai')
            ORDER BY symbol
            """;

    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final JdbcTemplate jdbc;

    public ClickHouseMarketBarLoader(@Qualifier("factorClickHouseJdbcTemplate") JdbcTemplate jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    @Override
    public BarSeries load(String symbol, LocalDate asOf, int maxBars) {
        Objects.requireNonNull(symbol);
        Objects.requireNonNull(asOf);
        if (maxBars <= 0) {
            throw new IllegalArgumentException("maxBars must be > 0, got " + maxBars);
        }

        // PIT 边界：asOf 日 23:59:59 (Asia/Shanghai)。
        // 用字符串而非 Timestamp 绑定，规避 driver 序列化 bug。
        String asOfStr = asOf.atTime(23, 59, 59).format(DATETIME_FMT);

        List<HistoricalBar> descList = jdbc.query(SQL_LOAD_ONE, ROW_MAPPER, symbol, asOfStr, maxBars);
        // ClickHouse 返回 desc；reverse 为 asc
        List<HistoricalBar> ascList = new ArrayList<>(descList);
        java.util.Collections.reverse(ascList);
        return new BarSeries(symbol, ascList);
    }

    /**
     * 列出某交易日有 bar 的全部 symbol（按字典序）。
     *
     * <p>用途：FactorComputeService 当请求方未指定 symbols 时，动态发现当日宇宙，避免硬编码列表漂移。
     */
    public List<String> listSymbolsOn(LocalDate tradeDate) {
        Objects.requireNonNull(tradeDate);
        String dateStr = tradeDate.toString();
        return jdbc.queryForList(SQL_LIST_SYMBOLS_ON_DATE, String.class, dateStr);
    }

    private static final RowMapper<HistoricalBar> ROW_MAPPER = (rs, i) -> {
        Timestamp ts = rs.getTimestamp("ts");
        LocalDate tradeDate = ts.toInstant().atZone(SHANGHAI).toLocalDate();
        return new HistoricalBar(
                rs.getString("symbol"),
                tradeDate,
                readBigDecimal(rs, "open"),
                readBigDecimal(rs, "high"),
                readBigDecimal(rs, "low"),
                readBigDecimal(rs, "close"),
                rs.getLong("volume"),
                readBigDecimal(rs, "amount"),
                rs.getInt("suspended") == 1
        );
    };

    private static BigDecimal readBigDecimal(ResultSet rs, String col) throws SQLException {
        BigDecimal v = rs.getBigDecimal(col);
        return v == null ? BigDecimal.ZERO : v;
    }
}
