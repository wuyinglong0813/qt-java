package com.quantumtrade.factor.impl;

import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.FactorOutcome;
import com.quantumtrade.factor.domain.FactorRegistry;
import com.quantumtrade.factor.domain.HistoricalBar;
import java.math.BigDecimal;
import org.springframework.stereotype.Component;

/**
 * MA5/MA20 偏离度 = MA5 / MA20 - 1，正值=短期高于中期（金叉态），负值=空头态。
 *
 * <p>窗口：max(5, 20) = 20，所以 series.size() ≥ 20 才能算。
 */
@Component
public class MaCross520Factor extends AbstractBarSeriesFactor {

    static final String FACTOR_ID = "ma_cross_5_20";
    static final String FACTOR_VERSION = "1.0.0";
    static final int SHORT_WIN = 5;
    static final int LONG_WIN = 20;

    public MaCross520Factor(FactorRegistry registry) {
        super(registry.find(FACTOR_ID, FACTOR_VERSION).orElseThrow(
                () -> new IllegalStateException("factor metadata missing: " + FACTOR_ID)));
    }

    @Override
    protected FactorOutcome doCompute(BarSeries series) {
        if (series.size() < LONG_WIN) {
            return FactorOutcome.nullWith(FactorOutcome.NullReason.INSUFFICIENT_BARS);
        }
        BigDecimal ma5 = avgClose(series, SHORT_WIN);
        BigDecimal ma20 = avgClose(series, LONG_WIN);
        if (ma20.signum() == 0) {
            return FactorOutcome.nullWith(FactorOutcome.NullReason.DIVIDE_BY_ZERO);
        }
        BigDecimal ratio = ma5.divide(ma20, SCALE, RM).subtract(BigDecimal.ONE);
        return FactorOutcome.of(ratio);
    }

    private static BigDecimal avgClose(BarSeries series, int window) {
        BigDecimal sum = BigDecimal.ZERO;
        for (HistoricalBar b : series.lastN(window)) {
            sum = sum.add(b.close());
        }
        return sum.divide(BigDecimal.valueOf(window), SCALE, RM);
    }
}
