package com.quantumtrade.market.adapter.clickhouse;

import com.quantumtrade.market.web.dto.MarketBarDto;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** 从 ClickHouse {@code qt.market_bar} 只读查询。 */
@Repository
public class MarketBarQueryRepository {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private static final String SQL_LIST_BY_DATE = """
            SELECT symbol, market, ts, open, high, low, close, volume, amount, suspended, daily_limit, source
            FROM qt.market_bar FINAL
            WHERE interval_unit = '1d'
              AND toDate(ts, 'Asia/Shanghai') = toDate(?, 'Asia/Shanghai')
            ORDER BY symbol
            """;

    private static final String SQL_HISTORY = """
            SELECT symbol, market, ts, open, high, low, close, volume, amount, suspended, daily_limit, source
            FROM qt.market_bar FINAL
            WHERE symbol = ?
              AND interval_unit = '1d'
              AND toDate(ts, 'Asia/Shanghai') >= toDate(?, 'Asia/Shanghai')
              AND toDate(ts, 'Asia/Shanghai') <= toDate(?, 'Asia/Shanghai')
            ORDER BY ts ASC
            """;

    private final JdbcTemplate jdbc;

    public MarketBarQueryRepository(@Qualifier("clickhouseJdbcTemplate") JdbcTemplate jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    public List<MarketBarDto> listByTradeDate(LocalDate tradeDate) {
        return jdbc.query(SQL_LIST_BY_DATE, ROW_MAPPER, tradeDate.toString());
    }

    public List<MarketBarDto> history(String symbol, LocalDate from, LocalDate to) {
        return jdbc.query(SQL_HISTORY, ROW_MAPPER, symbol, from.toString(), to.toString());
    }

    private static final RowMapper<MarketBarDto> ROW_MAPPER = (rs, i) -> mapRow(rs);

    private static MarketBarDto mapRow(ResultSet rs) throws SQLException {
        Timestamp ts = rs.getTimestamp("ts");
        LocalDate tradeDate = ts.toInstant().atZone(SHANGHAI).toLocalDate();
        return new MarketBarDto(
                rs.getString("symbol"),
                rs.getString("market"),
                tradeDate.toString(),
                readDecimal(rs, "open"),
                readDecimal(rs, "high"),
                readDecimal(rs, "low"),
                readDecimal(rs, "close"),
                rs.getLong("volume"),
                readDecimal(rs, "amount"),
                rs.getInt("suspended") == 1,
                rs.getInt("daily_limit"),
                rs.getString("source")
        );
    }

    private static BigDecimal readDecimal(ResultSet rs, String col) throws SQLException {
        BigDecimal v = rs.getBigDecimal(col);
        return v == null ? BigDecimal.ZERO : v;
    }
}
