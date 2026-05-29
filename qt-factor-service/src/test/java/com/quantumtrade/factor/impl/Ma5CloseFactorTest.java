package com.quantumtrade.factor.impl;

import static org.assertj.core.api.Assertions.assertThat;

import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.FactorRegistry;
import com.quantumtrade.infra.money.FactorValue;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.Test;

class Ma5CloseFactorTest {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final FactorRegistry registry = FactorTestFixtures.registry(
            "ma5_close", "ma10_close", "ma20_close",
            "ma_cross_5_20", "rsi14_close", "macd_hist",
            "mom_20d_return", "vol_20d_realized"
    );

    @Test
    void ma5_normal_returns_average_of_last_5_closes() {
        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 5, 18),
                10.0, 11.0, 12.0, 13.0, 14.0  // 5 个 close 全用上
        );
        Ma5CloseFactor f = new Ma5CloseFactor(registry);
        FactorValue v = f.compute(asOf(2026, 5, 22), series, Map.of());

        assertThat(v.isNull()).isFalse();
        // (10+11+12+13+14)/5 = 12
        assertThat(v.value()).isEqualByComparingTo(new BigDecimal("12.000000"));
    }

    @Test
    void ma5_uses_only_last_5_when_more_history_available() {
        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 5, 11),
                100.0, 200.0, 300.0,        // 早期的 3 根，应该被忽略
                10.0, 11.0, 12.0, 13.0, 14.0  // 最后 5 根
        );
        Ma5CloseFactor f = new Ma5CloseFactor(registry);
        FactorValue v = f.compute(asOf(2026, 5, 22), series, Map.of());
        assertThat(v.value()).isEqualByComparingTo(new BigDecimal("12.000000"));
    }

    @Test
    void ma5_returns_null_when_bars_insufficient() {
        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 5, 18),
                10.0, 11.0, 12.0, 13.0  // 只有 4 根
        );
        Ma5CloseFactor f = new Ma5CloseFactor(registry);
        FactorValue v = f.compute(asOf(2026, 5, 22), series, Map.of());
        assertThat(v.isNull()).isTrue();
    }

    private static Instant asOf(int y, int m, int d) {
        return LocalDate.of(y, m, d).atTime(23, 59).atZone(SHANGHAI).toInstant();
    }
}
