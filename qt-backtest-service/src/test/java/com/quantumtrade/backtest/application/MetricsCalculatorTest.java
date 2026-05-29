package com.quantumtrade.backtest.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.quantumtrade.backtest.domain.EquityPoint;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.Test;

class MetricsCalculatorTest {

    @Test
    void positiveReturns() {
        List<EquityPoint> curve = risingCurve(1000000, 100, 0.001); // 0.1% daily return
        MetricsCalculator.Metrics m = MetricsCalculator.calculate(curve, List.of(), List.of());
        assertThat(m.totalReturn().doubleValue()).isGreaterThan(0);
        assertThat(m.sharpeRatio().doubleValue()).isGreaterThan(0);
        assertThat(m.maxDrawdown().doubleValue()).isCloseTo(0, within(0.01));
        assertThat(m.winRate().doubleValue()).isCloseTo(1.0, within(0.01));
    }

    @Test
    void maxDrawdown_capturesPeakToTrough() {
        // 先涨后跌再涨：peak at 1.2M, trough at 0.9M
        List<EquityPoint> curve = List.of(
                new EquityPoint(d(1), bd(1000000), BigDecimal.ZERO, BigDecimal.ZERO),
                new EquityPoint(d(2), bd(1100000), bd(0.1), bd(0.1)),
                new EquityPoint(d(3), bd(1200000), bd(0.09), bd(0.2)),
                new EquityPoint(d(4), bd(900000), bd(-0.25), bd(-0.1)),
                new EquityPoint(d(5), bd(1300000), bd(0.44), bd(0.3))
        );
        MetricsCalculator.Metrics m = MetricsCalculator.calculate(curve, List.of(), List.of());
        // maxDd = (1200000 - 900000) / 1200000 = 0.25
        assertThat(m.maxDrawdown().doubleValue()).isCloseTo(0.25, within(0.01));
    }

    @Test
    void icCalculation() {
        List<Double> factors = List.of(0.05, 0.12, -0.03, 0.08, 0.15);
        List<Double> returns = List.of(0.01, 0.02, -0.01, 0.015, 0.03);
        MetricsCalculator.Metrics m = MetricsCalculator.calculate(
                risingCurve(1000000, 5, 0.001), factors, returns);
        assertThat(m.icPearson().doubleValue()).isGreaterThan(0);
    }

    @Test
    void emptyCurve_returnsZeros() {
        MetricsCalculator.Metrics m = MetricsCalculator.calculate(List.of(), List.of(), List.of());
        assertThat(m.totalReturn()).isEqualByComparingTo(BigDecimal.ZERO);
        assertThat(m.sharpeRatio()).isEqualByComparingTo(BigDecimal.ZERO);
    }

    private static List<EquityPoint> risingCurve(double initial, int days, double avgDailyReturn) {
        List<EquityPoint> curve = new ArrayList<>();
        BigDecimal startEquity = BigDecimal.valueOf(initial);
        BigDecimal equity = startEquity;
        curve.add(new EquityPoint(d(0), equity, BigDecimal.ZERO, BigDecimal.ZERO));
        for (int i = 1; i <= days; i++) {
            // 使用变化的收益率，避免标准差为零
            double r = avgDailyReturn * (0.5 + Math.sin(i * 0.7) * 0.5);
            equity = equity.multiply(BigDecimal.valueOf(1 + r));
            BigDecimal ret = BigDecimal.valueOf(r).setScale(6, java.math.RoundingMode.HALF_UP);
            BigDecimal cumRet = equity.subtract(startEquity)
                    .divide(startEquity, java.math.RoundingMode.HALF_UP);
            curve.add(new EquityPoint(d(i), equity, ret, cumRet));
        }
        return curve;
    }

    private static java.time.LocalDate d(int daysFromStart) {
        return java.time.LocalDate.of(2025, 1, 1).plusDays(daysFromStart);
    }

    private static BigDecimal bd(double v) {
        return BigDecimal.valueOf(v).setScale(2, java.math.RoundingMode.HALF_UP);
    }
}
