package com.quantumtrade.factor.adapter.clickhouse;

import com.quantumtrade.factor.config.ClickHouseProperties;
import com.quantumtrade.factor.domain.FactorOutcome;
import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.infra.errors.ExternalException;
import java.math.BigDecimal;
import java.sql.PreparedStatement;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.BatchPreparedStatementSetter;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

/**
 * 因子值写入 {@code qt.factor_value}（ReplacingMergeTree 引擎，幂等）。
 *
 * <p>主键 (factor_id, factor_version, symbol, as_of) — 相同主键的多次写入由引擎合并保留 compute_at 最新的版本。
 *
 * <p>批量提交：每批 ≤ batchSize，超过则分批提交。
 */
@Repository
public class FactorValueRepository {

    private static final Logger log = LoggerFactory.getLogger(FactorValueRepository.class);
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    /**
     * SQL 设计要点：as_of/compute_at 用 {@code toDateTime64(?, 3, 'Asia/Shanghai')} 显式转换，
     * 规避 ClickHouse JDBC 对 java.sql.Timestamp 的拼接缺陷（详见 ClickHouseMarketBarLoader 注释）。
     */
    private static final String SQL_INSERT = """
            INSERT INTO qt.factor_value
            (factor_id, factor_version, symbol, market, as_of, value, null_reason, compute_at)
            VALUES (?, ?, ?, ?, toDateTime64(?, 3, 'Asia/Shanghai'), ?, ?, toDateTime64(?, 3, 'Asia/Shanghai'))
            """;

    private static final DateTimeFormatter DATETIME_FMT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS");

    private final JdbcTemplate jdbc;
    private final int batchSize;

    public FactorValueRepository(@Qualifier("factorClickHouseJdbcTemplate") JdbcTemplate jdbc,
                                 ClickHouseProperties props) {
        this.jdbc = Objects.requireNonNull(jdbc);
        this.batchSize = props.getBatchSize();
    }

    /**
     * 批量写入因子值。
     *
     * @return 实际写入行数
     */
    public int insertBatch(List<FactorValueRow> rows) {
        Objects.requireNonNull(rows);
        if (rows.isEmpty()) {
            return 0;
        }
        // 用字符串绑定 as_of / compute_at（详见 SQL_INSERT 注释）
        String computeAtStr = Instant.now().atZone(SHANGHAI).toLocalDateTime().format(DATETIME_FMT);
        int total = 0;
        for (int i = 0; i < rows.size(); i += batchSize) {
            int end = Math.min(rows.size(), i + batchSize);
            List<FactorValueRow> chunk = rows.subList(i, end);
            try {
                int[] r = jdbc.batchUpdate(SQL_INSERT, new BatchPreparedStatementSetter() {
                    @Override
                    public void setValues(PreparedStatement ps, int idx) throws SQLException {
                        FactorValueRow row = chunk.get(idx);
                        ps.setString(1, row.factorId());
                        ps.setString(2, row.factorVersion());
                        ps.setString(3, row.symbol());
                        ps.setString(4, row.market());
                        String asOfStr = row.asOf().atTime(15, 0).format(DATETIME_FMT);
                        ps.setString(5, asOfStr);
                        if (row.outcome().value() != null) {
                            ps.setBigDecimal(6, row.outcome().value());
                        } else {
                            ps.setNull(6, java.sql.Types.DECIMAL);
                        }
                        ps.setString(7, row.outcome().nullReason() == null
                                ? "" : row.outcome().nullReason().name());
                        ps.setString(8, computeAtStr);
                    }

                    @Override
                    public int getBatchSize() {
                        return chunk.size();
                    }
                });
                for (int v : r) {
                    if (v >= 0) total += v;
                }
            } catch (RuntimeException ex) {
                log.error("factor_value batch insert failed chunk[{},{})", i, end, ex);
                throw new ExternalException(ErrorCode.SYS_INTERNAL_ERROR, "clickhouse",
                        "factor_value 批量写入失败: " + ex.getMessage(), ex);
            }
        }
        log.info("factor_value inserted rows={} batches={}", total, (rows.size() + batchSize - 1) / batchSize);
        return total;
    }

    /**
     * 单条记录（用 record 而不是 builder，因为字段少且都必填）。
     */
    public record FactorValueRow(
            String factorId,
            String factorVersion,
            String symbol,
            String market,
            LocalDate asOf,
            FactorOutcome outcome
    ) {
        public FactorValueRow {
            Objects.requireNonNull(factorId);
            Objects.requireNonNull(factorVersion);
            Objects.requireNonNull(symbol);
            Objects.requireNonNull(market);
            Objects.requireNonNull(asOf);
            Objects.requireNonNull(outcome);
        }
    }

    /** 便利构造：从 FactorOutcome 构造，市场固定（适配 P0 沪深 300）。 */
    public static FactorValueRow row(String factorId, String factorVersion, String symbol,
                                     String market, LocalDate asOf, FactorOutcome outcome) {
        // 显式忽略 value 字段以避免 unused 警告（保留方法签名便于未来扩展）
        @SuppressWarnings("unused") BigDecimal v = outcome.value();
        return new FactorValueRow(factorId, factorVersion, symbol, market, asOf, outcome);
    }
}
