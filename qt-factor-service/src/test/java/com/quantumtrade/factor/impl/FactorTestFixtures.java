package com.quantumtrade.factor.impl;

import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.FactorMetadata;
import com.quantumtrade.factor.domain.FactorRegistry;
import com.quantumtrade.factor.domain.HistoricalBar;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/**
 * 单测共享 fixture：手工构造 BarSeries 与最小化 FactorRegistry。
 */
final class FactorTestFixtures {

    private FactorTestFixtures() {
    }

    static FactorRegistry registry(String... ids) {
        FactorRegistry r = new FactorRegistry();
        for (String id : ids) {
            r.register(metadata(id, "1.0.0"));
        }
        return r;
    }

    static FactorMetadata metadata(String id, String version) {
        return new FactorMetadata(
                id, version, "price_volume", "test", "test", "draft",
                "5d", "daily", "low", true, "drop",
                "test economic logic",
                List.of("test"),
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 1, 1),
                Map.of()
        );
    }

    /** 构造一段 close 序列，open/high/low/preClose 都置同值简化测试。 */
    static BarSeries seriesOfCloses(String symbol, LocalDate startDate, double... closes) {
        List<HistoricalBar> bars = new ArrayList<>(closes.length);
        LocalDate d = startDate;
        for (double c : closes) {
            BigDecimal bd = BigDecimal.valueOf(c).setScale(4, java.math.RoundingMode.HALF_UP);
            bars.add(new HistoricalBar(
                    symbol, d, bd, bd, bd, bd, 1_000_000L, bd.multiply(BigDecimal.valueOf(1_000_000L)),
                    false
            ));
            d = d.plusDays(1);
        }
        return new BarSeries(symbol, bars);
    }
}
