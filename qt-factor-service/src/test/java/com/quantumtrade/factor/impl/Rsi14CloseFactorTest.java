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

class Rsi14CloseFactorTest {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final FactorRegistry registry = FactorTestFixtures.registry(
            "ma5_close", "ma10_close", "ma20_close",
            "ma_cross_5_20", "rsi14_close", "macd_hist",
            "mom_20d_return", "vol_20d_realized"
    );

    @Test
    void rsi_returns_100_when_all_gains() {
        double[] closes = new double[20];
        for (int i = 0; i < 20; i++) closes[i] = 10.0 + i; // 每天涨 1

        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 4, 1), closes
        );
        Rsi14CloseFactor f = new Rsi14CloseFactor(registry);
        FactorValue v = f.compute(asOf(2026, 4, 30), series, Map.of());
        assertThat(v.isNull()).isFalse();
        // 全涨 → avgLoss=0 → RSI=100
        assertThat(v.doubleValue()).isEqualTo(100.0);
    }

    @Test
    void rsi_returns_0_when_all_losses() {
        double[] closes = new double[20];
        for (int i = 0; i < 20; i++) closes[i] = 30.0 - i; // 每天跌 1

        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 4, 1), closes
        );
        Rsi14CloseFactor f = new Rsi14CloseFactor(registry);
        FactorValue v = f.compute(asOf(2026, 4, 30), series, Map.of());
        assertThat(v.doubleValue()).isEqualTo(0.0);
    }

    @Test
    void rsi_returns_null_when_prices_unchanged() {
        double[] closes = new double[20];
        for (int i = 0; i < 20; i++) closes[i] = 50.0;

        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 4, 1), closes
        );
        Rsi14CloseFactor f = new Rsi14CloseFactor(registry);
        FactorValue v = f.compute(asOf(2026, 4, 30), series, Map.of());
        // avgGain=0 && avgLoss=0
        assertThat(v.isNull()).isTrue();
    }

    @Test
    void rsi_balanced_yields_exactly_50() {
        // 长度刚好 15 (= PERIOD + 1)，14 个差异：7 gain + 7 loss → RS=1 → RSI=50
        // 不附加额外 close，避免 Wilder 平滑引入偏移
        double[] closes = new double[15];
        closes[0] = 50.0;
        for (int i = 1; i < 15; i++) {
            // i=1 涨, i=2 跌, ..., i=14 跌 (14 个差异, 7 涨 7 跌)
            closes[i] = closes[i - 1] + (i % 2 == 1 ? 1.0 : -1.0);
        }
        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 4, 1), closes
        );
        Rsi14CloseFactor f = new Rsi14CloseFactor(registry);
        FactorValue v = f.compute(asOf(2026, 4, 30), series, Map.of());
        assertThat(v.doubleValue()).isCloseTo(50.0, within(1e-6));
    }

    @Test
    void rsi_insufficient_bars_returns_null() {
        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 4, 1),
                10, 11, 12, 13, 14  // 5 < 15
        );
        Rsi14CloseFactor f = new Rsi14CloseFactor(registry);
        FactorValue v = f.compute(asOf(2026, 4, 30), series, Map.of());
        assertThat(v.isNull()).isTrue();
    }

    private static Instant asOf(int y, int m, int d) {
        return LocalDate.of(y, m, d).atTime(23, 59).atZone(SHANGHAI).toInstant();
    }
}
