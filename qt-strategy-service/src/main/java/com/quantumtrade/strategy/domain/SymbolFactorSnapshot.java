package com.quantumtrade.strategy.domain;

import com.quantumtrade.strategy.adapter.factor.RemoteFactorValueDto;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** 单只标的在 asOf 日的因子快照（factorId → value）。 */
public final class SymbolFactorSnapshot {

    private final String symbol;
    private final String market;
    private final Map<String, BigDecimal> factors;

    public SymbolFactorSnapshot(String symbol, String market, Map<String, BigDecimal> factors) {
        this.symbol = symbol;
        this.market = market;
        this.factors = Map.copyOf(factors);
    }

    public static Map<String, SymbolFactorSnapshot> fromRemoteRows(List<RemoteFactorValueDto> rows) {
        Map<String, SymbolFactorSnapshotBuilder> builders = new HashMap<>();
        for (RemoteFactorValueDto row : rows) {
            if (!row.hasValue()) {
                continue;
            }
            builders.computeIfAbsent(row.symbol(), s -> new SymbolFactorSnapshotBuilder(s, row.market()))
                    .put(row.factorId(), row.value());
        }
        Map<String, SymbolFactorSnapshot> result = new HashMap<>();
        for (SymbolFactorSnapshotBuilder b : builders.values()) {
            result.put(b.symbol, b.build());
        }
        return result;
    }

    public String symbol() { return symbol; }
    public String market() { return market; }
    public Map<String, BigDecimal> factors() { return factors; }

    /** 返回此快照中所有因子 ID 的集合。 */
    public java.util.Set<String> factorIds() {
        return factors.keySet();
    }

    public BigDecimal factor(String factorId) {
        return factors.get(factorId);
    }

    private static final class SymbolFactorSnapshotBuilder {
        private final String symbol;
        private final String market;
        private final Map<String, BigDecimal> factors = new HashMap<>();

        SymbolFactorSnapshotBuilder(String symbol, String market) {
            this.symbol = symbol;
            this.market = market;
        }

        void put(String factorId, BigDecimal value) {
            factors.put(factorId, value);
        }

        SymbolFactorSnapshot build() {
            return new SymbolFactorSnapshot(symbol, market, factors);
        }
    }
}
