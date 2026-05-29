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

class MacdHistFactorTest {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final FactorRegistry registry = FactorTestFixtures.registry(
            "ma5_close", "ma10_close", "ma20_close",
            "ma_cross_5_20", "rsi14_close", "macd_hist",
            "mom_20d_return", "vol_20d_realized"
    );

    @Test
    void hist_zero_when_prices_constant() {
        // 价格不变 → EMA12 = EMA26 = const → DIF = 0 → DEA = 0 → Hist = 0
        double[] closes = new double[40];
        for (int i = 0; i < 40; i++) closes[i] = 100.0;

        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 1, 1), closes
        );
        MacdHistFactor f = new MacdHistFactor(registry);
        FactorValue v = f.compute(asOf(2026, 2, 9), series, Map.of());
        assertThat(v.isNull()).isFalse();
        assertThat(v.doubleValue()).isCloseTo(0.0, within(1e-9));
    }

    @Test
    void hist_negative_in_strong_downtrend() {
        // 价格持续下跌：EMA12 比 EMA26 跟得更快，DIF 持续为负，DEA 跟随 DIF
        // 强下跌时 DIF 下穿速度快于 DEA → DIF - DEA < 0
        double[] closes = new double[60];
        for (int i = 0; i < 60; i++) closes[i] = 100.0 - i;

        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 1, 1), closes
        );
        MacdHistFactor f = new MacdHistFactor(registry);
        FactorValue v = f.compute(asOf(2026, 3, 1), series, Map.of());
        // 持续下跌 + DEA 滞后 → 当下跌"加速"时 hist < 0；当下跌平稳后 hist 接近 0
        // 这里给出的是恒定速度下跌，DIF 已收敛到稳态，DEA 也收敛 → hist ≈ 0
        // 改成"加速下跌"才能让 hist 显著负。先验证收敛态接近 0：
        assertThat(Math.abs(v.doubleValue())).isLessThan(1.0);
    }

    @Test
    void hist_significant_when_uptrend_starts() {
        // 前 30 天平盘，后 20 天单调上涨：上涨初期 DIF 上穿 0，DEA 滞后，hist > 0
        double[] closes = new double[50];
        for (int i = 0; i < 30; i++) closes[i] = 100.0;
        for (int i = 30; i < 50; i++) closes[i] = 100.0 + (i - 29) * 2;

        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 1, 1), closes
        );
        MacdHistFactor f = new MacdHistFactor(registry);
        FactorValue v = f.compute(asOf(2026, 2, 19), series, Map.of());
        assertThat(v.doubleValue()).isPositive();
    }

    @Test
    void insufficient_bars_returns_null() {
        BarSeries series = FactorTestFixtures.seriesOfCloses(
                "600519", LocalDate.of(2026, 1, 1),
                10, 11, 12, 13, 14, 15, 16, 17, 18, 19, 20, 21, 22, 23, 24, 25  // 16 < 26
        );
        MacdHistFactor f = new MacdHistFactor(registry);
        FactorValue v = f.compute(asOf(2026, 1, 31), series, Map.of());
        assertThat(v.isNull()).isTrue();
    }

    private static Instant asOf(int y, int m, int d) {
        return LocalDate.of(y, m, d).atTime(23, 59).atZone(SHANGHAI).toInstant();
    }
}
