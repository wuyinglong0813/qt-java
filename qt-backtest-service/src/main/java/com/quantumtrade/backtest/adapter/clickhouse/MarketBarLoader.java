package com.quantumtrade.backtest.adapter.clickhouse;

import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;

/**
 * PIT 安全的历史 K 线加载器。只返回 asOf 当日及之前的数据。
 */
@Component
public class MarketBarLoader {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final JdbcTemplate jdbc;

    public MarketBarLoader(JdbcTemplate clickHouseJdbcTemplate) {
        this.jdbc = clickHouseJdbcTemplate;
    }

    public record Bar(String symbol, LocalDate tradeDate, BigDecimal open, BigDecimal high,
                       BigDecimal low, BigDecimal close, long volume, BigDecimal amount, boolean suspended) {}

    /**
     * 加载单只标的的历史 K 线（升序，旧→新），PIT 安全。
     */
    public List<Bar> load(String symbol, LocalDate asOf, int maxBars) {
        ZonedDateTime pitEnd = asOf.atTime(23, 59, 59).atZone(SHANGHAI);
        String sql = """
                SELECT symbol, ts, open, high, low, close, volume, amount, suspended
                FROM qt.market_bar FINAL
                WHERE symbol = ? AND interval_unit = '1d'
                  AND ts <= toDateTime(? / 1000, 'Asia/Shanghai')
                ORDER BY ts DESC LIMIT ?
                """;
        List<Bar> rows = jdbc.query(sql, this::mapRow,
                symbol, pitEnd.toInstant().toEpochMilli(), maxBars);
        List<Bar> bars = new ArrayList<>(rows.size());
        for (int i = rows.size() - 1; i >= 0; i--) bars.add(rows.get(i));
        return bars;
    }

    /** 列出某交易日有 bar 的所有 symbol */
    public List<String> listSymbolsOn(LocalDate tradeDate) {
        return jdbc.query(
                "SELECT DISTINCT symbol FROM qt.market_bar FINAL WHERE interval_unit = '1d' AND toDate(ts, 'Asia/Shanghai') = toDate(?, 'Asia/Shanghai') ORDER BY symbol",
                (rs, rowNum) -> rs.getString("symbol"), tradeDate.toString());
    }

    private Bar mapRow(ResultSet rs, int rowNum) throws SQLException {
        long epochMs = rs.getTimestamp("ts").getTime();
        LocalDate date = Instant.ofEpochMilli(epochMs).atZone(SHANGHAI).toLocalDate();
        return new Bar(rs.getString("symbol"), date, rs.getBigDecimal("open"),
                rs.getBigDecimal("high"), rs.getBigDecimal("low"), rs.getBigDecimal("close"),
                rs.getLong("volume"), rs.getBigDecimal("amount"), rs.getBoolean("suspended"));
    }
}
