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

class Mom20dReturnFactorTest {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final FactorRegistry registry = FactorTestFixtures.registry(
            "ma5_close", "ma10_close", "ma20_close",
            "ma_cross_5_20", "rsi14_close", "macd_hist",
            "mom_20d_return", "vol_20d_realized"
    );

    @Test
    void mom_log_return_correct() {
        // 21 个 close: start=100, end=110 → log(110/100) ≈ 0.0953
        double[] closes = new double[21];
        closes[0] = 100.0;
        for (int i = 1; i < 20; i++) closes[i] = 105.0; // 中间无所谓
        closes[20] = 110.0;

        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 4, 1), closes
        );
        Mom20dReturnFactor f = new Mom20dReturnFactor(registry);
        FactorValue v = f.compute(asOf(2026, 4, 30), series, Map.of());
        assertThat(v.doubleValue()).isCloseTo(Math.log(1.1), within(1e-6));
    }

    @Test
    void mom_negative_when_down() {
        double[] closes = new double[21];
        closes[0] = 100.0;
        for (int i = 1; i < 20; i++) closes[i] = 95.0;
        closes[20] = 90.0;

        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 4, 1), closes
        );
        Mom20dReturnFactor f = new Mom20dReturnFactor(registry);
        FactorValue v = f.compute(asOf(2026, 4, 30), series, Map.of());
        assertThat(v.doubleValue()).isCloseTo(Math.log(0.9), within(1e-6));
        assertThat(v.doubleValue()).isNegative();
    }

    @Test
    void insufficient_bars_returns_null() {
        double[] closes = new double[20];  // 20 < 21
        for (int i = 0; i < 20; i++) closes[i] = 100.0;
        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 4, 1), closes
        );
        Mom20dReturnFactor f = new Mom20dReturnFactor(registry);
        FactorValue v = f.compute(asOf(2026, 4, 30), series, Map.of());
        assertThat(v.isNull()).isTrue();
    }

    private static Instant asOf(int y, int m, int d) {
        return LocalDate.of(y, m, d).atTime(23, 59).atZone(SHANGHAI).toInstant();
    }
}
