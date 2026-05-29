package com.quantumtrade.factor.impl;

import static org.assertj.core.api.Assertions.assertThat;

import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.FactorRegistry;
import com.quantumtrade.infra.money.FactorValue;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import org.junit.jupiter.api.Test;

class MaCross520FactorTest {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final FactorRegistry registry = FactorTestFixtures.registry(
            "ma5_close", "ma10_close", "ma20_close",
            "ma_cross_5_20", "rsi14_close", "macd_hist",
            "mom_20d_return", "vol_20d_realized"
    );

    @Test
    void cross_zero_when_all_equal() {
        // 20 个相同 close → MA5 = MA20 → ratio = 0
        double[] closes = new double[20];
        for (int i = 0; i < 20; i++) closes[i] = 50.0;

        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 4, 1), closes
        );
        MaCross520Factor f = new MaCross520Factor(registry);
        FactorValue v = f.compute(asOf(2026, 4, 30), series, Map.of());
        assertThat(v.isNull()).isFalse();
        assertThat(v.doubleValue()).isCloseTo(0.0, org.assertj.core.api.Assertions.within(1e-9));
    }

    @Test
    void cross_positive_when_recent_higher() {
        // 前 15 个 close = 10，后 5 个 close = 15
        // MA20 = (15*10 + 5*15) / 20 = (150 + 75) / 20 = 11.25
        // MA5  = 15.0
        // ratio = 15.0 / 11.25 - 1 = 1/3 ≈ 0.333
        double[] closes = new double[20];
        for (int i = 0; i < 15; i++) closes[i] = 10.0;
        for (int i = 15; i < 20; i++) closes[i] = 15.0;

        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 4, 1), closes
        );
        MaCross520Factor f = new MaCross520Factor(registry);
        FactorValue v = f.compute(asOf(2026, 4, 30), series, Map.of());
        assertThat(v.doubleValue()).isCloseTo(1.0 / 3, org.assertj.core.api.Assertions.within(1e-6));
    }

    @Test
    void insufficient_bars_returns_null() {
        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 4, 1),
                10, 11, 12, 13, 14, 15, 16, 17, 18, 19  // 只有 10 根
        );
        MaCross520Factor f = new MaCross520Factor(registry);
        FactorValue v = f.compute(asOf(2026, 4, 30), series, Map.of());
        assertThat(v.isNull()).isTrue();
    }

    private static Instant asOf(int y, int m, int d) {
        return LocalDate.of(y, m, d).atTime(23, 59).atZone(SHANGHAI).toInstant();
    }
}
