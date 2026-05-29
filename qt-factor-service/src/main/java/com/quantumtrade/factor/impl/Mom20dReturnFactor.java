package com.quantumtrade.factor.impl;

import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.FactorOutcome;
import com.quantumtrade.factor.domain.FactorRegistry;
import com.quantumtrade.factor.domain.HistoricalBar;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 20 日累计对数收益率：{@code ln(close[t] / close[t-20])}。
 *
 * <p>需要 ≥ 21 根 bar（含 t 自己），即 21 个连续收盘价。
 *
 * <p>使用 {@link Math#log(double)}：BigDecimal 没有原生 log，
 * 转 double 计算，精度损失 ≤ 1e-15，远小于 scale=6。
 */
@Component
public class Mom20dReturnFactor extends AbstractBarSeriesFactor {

    static final String FACTOR_ID = "mom_20d_return";
    static final String FACTOR_VERSION = "1.0.0";
    static final int WINDOW = 20;

    public Mom20dReturnFactor(FactorRegistry registry) {
        super(registry.find(FACTOR_ID, FACTOR_VERSION).orElseThrow(
                () -> new IllegalStateException("factor metadata missing: " + FACTOR_ID)));
    }

    @Override
    protected FactorOutcome doCompute(BarSeries series) {
        if (series.size() < WINDOW + 1) {
            return FactorOutcome.nullWith(FactorOutcome.NullReason.INSUFFICIENT_BARS);
        }
        List<HistoricalBar> last = series.lastN(WINDOW + 1);
        BigDecimal start = last.get(0).close();
        BigDecimal end = last.get(WINDOW).close();
        if (start.signum() <= 0 || end.signum() <= 0) {
            return FactorOutcome.nullWith(FactorOutcome.NullReason.DIVIDE_BY_ZERO);
        }
        double ret = Math.log(end.doubleValue() / start.doubleValue());
        return FactorOutcome.of(BigDecimal.valueOf(ret).setScale(SCALE, RM));
    }
}
