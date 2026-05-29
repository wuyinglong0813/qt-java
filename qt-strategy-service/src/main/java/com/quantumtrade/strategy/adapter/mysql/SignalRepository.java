package com.quantumtrade.strategy.adapter.mysql;

import com.quantumtrade.strategy.domain.SignalRecord;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class SignalRepository {

    private static final String SQL_INSERT = """
            INSERT INTO t_signal
            (signal_id, as_of_epoch_ms, symbol, market, strategy_id, strategy_version,
             model_id, model_version, probability, confidence, horizon, risk_level, disclaimer, payload)
            VALUES (?,?,?,?,?,?,NULL,NULL,?,?,?,?,?,?)
            """;

    private static final String SQL_DELETE_BY_ASOF_STRATEGY = """
            DELETE FROM t_signal
            WHERE as_of_epoch_ms = ? AND strategy_id = ? AND strategy_version = ?
            """;

    private static final String SQL_COUNT = """
            SELECT COUNT(*) FROM t_signal WHERE 1=1
            """;

    private static final String SQL_LIST = """
            SELECT signal_id, as_of_epoch_ms, symbol, market, strategy_id, strategy_version,
                   probability, confidence, horizon, risk_level, disclaimer, payload
            FROM t_signal WHERE 1=1
            """;

    private static final String SQL_FIND_ONE = """
            SELECT signal_id, as_of_epoch_ms, symbol, market, strategy_id, strategy_version,
                   probability, confidence, horizon, risk_level, disclaimer, payload
            FROM t_signal WHERE signal_id = ?
            """;

    private final JdbcTemplate jdbc;

    public SignalRepository(@Qualifier("strategyJdbcTemplate") JdbcTemplate jdbc) {
        this.jdbc = Objects.requireNonNull(jdbc);
    }

    public int deleteByAsOfStrategy(long asOfEpochMs, String strategyId, String strategyVersion) {
        return jdbc.update(SQL_DELETE_BY_ASOF_STRATEGY, asOfEpochMs, strategyId, strategyVersion);
    }

    public int insertBatch(List<SignalRecord> rows) {
        if (rows.isEmpty()) {
            return 0;
        }
        int[][] counts = jdbc.batchUpdate(SQL_INSERT, rows, rows.size(), this::bindInsert);
        int total = 0;
        for (int[] batch : counts) {
            for (int c : batch) {
                if (c >= 0) total += c;
            }
        }
        return total;
    }

    private void bindInsert(PreparedStatement ps, SignalRecord row) throws SQLException {
        ps.setString(1, row.signalId());
        ps.setLong(2, row.asOfEpochMs());
        ps.setString(3, row.symbol());
        ps.setString(4, row.market());
        ps.setString(5, row.strategyId());
        ps.setString(6, row.strategyVersion());
        ps.setBigDecimal(7, row.probability());
        ps.setBigDecimal(8, row.confidence());
        ps.setString(9, row.horizon());
        ps.setString(10, row.riskLevel());
        ps.setString(11, row.disclaimer());
        ps.setString(12, row.payloadJson());
    }

    public long count(Long asOfEpochMs, String strategyId) {
        StringBuilder sql = new StringBuilder(SQL_COUNT);
        List<Object> args = new java.util.ArrayList<>();
        appendFilters(sql, args, asOfEpochMs, strategyId);
        Long n = jdbc.queryForObject(sql.toString(), Long.class, args.toArray());
        return n == null ? 0L : n;
    }

    public List<SignalRecord> findPage(Long asOfEpochMs, String strategyId, int offset, int limit) {
        StringBuilder sql = new StringBuilder(SQL_LIST);
        List<Object> args = new java.util.ArrayList<>();
        appendFilters(sql, args, asOfEpochMs, strategyId);
        sql.append(" ORDER BY probability DESC, symbol ASC LIMIT ? OFFSET ?");
        args.add(limit);
        args.add(offset);
        return jdbc.query(sql.toString(), ROW_MAPPER, args.toArray());
    }

    public Optional<SignalRecord> findBySignalId(String signalId) {
        List<SignalRecord> rows = jdbc.query(SQL_FIND_ONE, ROW_MAPPER, signalId);
        return rows.isEmpty() ? Optional.empty() : Optional.of(rows.get(0));
    }

    private static void appendFilters(StringBuilder sql, List<Object> args,
                                      Long asOfEpochMs, String strategyId) {
        if (asOfEpochMs != null) {
            sql.append(" AND as_of_epoch_ms = ?");
            args.add(asOfEpochMs);
        }
        if (strategyId != null && !strategyId.isBlank()) {
            sql.append(" AND strategy_id = ?");
            args.add(strategyId);
        }
    }

    private static final RowMapper<SignalRecord> ROW_MAPPER = (rs, i) -> new SignalRecord(
            rs.getString("signal_id"),
            rs.getLong("as_of_epoch_ms"),
            rs.getString("symbol"),
            rs.getString("market"),
            rs.getString("strategy_id"),
            rs.getString("strategy_version"),
            rs.getBigDecimal("probability"),
            rs.getBigDecimal("confidence"),
            rs.getString("horizon"),
            rs.getString("risk_level"),
            rs.getString("disclaimer"),
            rs.getString("payload")
    );
}
