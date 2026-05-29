package com.quantumtrade.factor.impl;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.FactorRegistry;
import com.quantumtrade.infra.money.FactorValue;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.Test;

class Vol20dRealizedFactorTest {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final FactorRegistry registry = FactorTestFixtures.registry(
            "ma5_close", "ma10_close", "ma20_close",
            "ma_cross_5_20", "rsi14_close", "macd_hist",
            "mom_20d_return", "vol_20d_realized"
    );

    @Test
    void vol_zero_when_prices_constant() {
        double[] closes = new double[21];
        for (int i = 0; i < 21; i++) closes[i] = 100.0;

        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 4, 1), closes
        );
        Vol20dRealizedFactor f = new Vol20dRealizedFactor(registry);
        FactorValue v = f.compute(asOf(2026, 4, 30), series, Map.of());
        assertThat(v.doubleValue()).isCloseTo(0.0, within(1e-9));
    }

    @Test
    void vol_positive_with_oscillation() {
        // 价格上下交替波动 ±2% → 已实现波动率 > 0
        double[] closes = new double[21];
        closes[0] = 100.0;
        for (int i = 1; i < 21; i++) {
            closes[i] = closes[i - 1] * (i % 2 == 1 ? 1.02 : 0.98);
        }
        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 4, 1), closes
        );
        Vol20dRealizedFactor f = new Vol20dRealizedFactor(registry);
        FactorValue v = f.compute(asOf(2026, 4, 30), series, Map.of());
        // 日波动 ~2%，年化 ~ 2% * sqrt(252) ≈ 0.317
        assertThat(v.doubleValue()).isCloseTo(0.317, within(0.02));
    }

    @Test
    void insufficient_bars_returns_null() {
        double[] closes = new double[20];
        for (int i = 0; i < 20; i++) closes[i] = 100.0;
        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 4, 1), closes
        );
        Vol20dRealizedFactor f = new Vol20dRealizedFactor(registry);
        FactorValue v = f.compute(asOf(2026, 4, 30), series, Map.of());
        assertThat(v.isNull()).isTrue();
    }

    private static Instant asOf(int y, int m, int d) {
        return LocalDate.of(y, m, d).atTime(23, 59).atZone(SHANGHAI).toInstant();
    }
}
