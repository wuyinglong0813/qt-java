package com.quantumtrade.factor.adapter.clickhouse;

import com.quantumtrade.factor.web.dto.FactorValueDto;
import java.math.BigDecimal;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

/** 从 ClickHouse {@code qt.factor_value} 只读查询。 */
@Repository
public class FactorValueQueryRepository {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final JdbcTemplate jdbc;

    public FactorValueQueryRepository(@Qualifier("factorClickHouseJdbcTemplate") JdbcTemplate jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    /**
     * 按 asOf 日查询因子值矩阵；可选 symbol / factorId 过滤。
     */
    public List<FactorValueDto> list(LocalDate asOf, String symbol, String factorId) {
        StringBuilder sql = new StringBuilder("""
                SELECT factor_id, factor_version, symbol, market, as_of, value, null_reason
                FROM qt.factor_value FINAL
                WHERE toDate(as_of, 'Asia/Shanghai') = toDate(?, 'Asia/Shanghai')
                """);
        List<Object> args = new ArrayList<>();
        args.add(asOf.toString());
        if (symbol != null && !symbol.isBlank()) {
            sql.append(" AND symbol = ?");
            args.add(symbol);
        }
        if (factorId != null && !factorId.isBlank()) {
            sql.append(" AND factor_id = ?");
            args.add(factorId);
        }
        sql.append(" ORDER BY symbol, factor_id");
        return jdbc.query(sql.toString(), ROW_MAPPER, args.toArray());
    }

    private static final RowMapper<FactorValueDto> ROW_MAPPER = (rs, i) -> mapRow(rs);

    private static FactorValueDto mapRow(ResultSet rs) throws SQLException {
        Timestamp asOfTs = rs.getTimestamp("as_of");
        LocalDate asOfDate = asOfTs.toInstant().atZone(SHANGHAI).toLocalDate();
        BigDecimal value = rs.getBigDecimal("value");
        String nullReason = rs.getString("null_reason");
        if (nullReason != null && nullReason.isBlank()) {
            nullReason = null;
        }
        return new FactorValueDto(
                rs.getString("factor_id"),
                rs.getString("factor_version"),
                rs.getString("symbol"),
                rs.getString("market"),
                asOfDate.toString(),
                value,
                nullReason
        );
    }
}
