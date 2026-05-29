package com.quantumtrade.factor.impl;

import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.FactorOutcome;
import com.quantumtrade.factor.domain.FactorRegistry;
import com.quantumtrade.factor.domain.HistoricalBar;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * 20 日年化已实现波动率：日对数收益率的样本标准差 × √252。
 *
 * <p>需要 ≥ 21 根 bar（21 个 close 得 20 个 return）。
 *
 * <p>用样本标准差（n-1 自由度），与学术/业界主流定义一致。
 */
@Component
public class Vol20dRealizedFactor extends AbstractBarSeriesFactor {

    static final String FACTOR_ID = "vol_20d_realized";
    static final String FACTOR_VERSION = "1.0.0";
    static final int WINDOW = 20;
    private static final double SQRT_252 = Math.sqrt(252.0);

    public Vol20dRealizedFactor(FactorRegistry registry) {
        super(registry.find(FACTOR_ID, FACTOR_VERSION).orElseThrow(
                () -> new IllegalStateException("factor metadata missing: " + FACTOR_ID)));
    }

    @Override
    protected FactorOutcome doCompute(BarSeries series) {
        if (series.size() < WINDOW + 1) {
            return FactorOutcome.nullWith(FactorOutcome.NullReason.INSUFFICIENT_BARS);
        }
        List<HistoricalBar> last = series.lastN(WINDOW + 1);
        double[] logReturns = new double[WINDOW];
        for (int i = 0; i < WINDOW; i++) {
            double prev = last.get(i).close().doubleValue();
            double curr = last.get(i + 1).close().doubleValue();
            if (prev <= 0 || curr <= 0) {
                return FactorOutcome.nullWith(FactorOutcome.NullReason.DIVIDE_BY_ZERO);
            }
            logReturns[i] = Math.log(curr / prev);
        }
        double mean = 0.0;
        for (double r : logReturns) {
            mean += r;
        }
        mean /= WINDOW;
        double sq = 0.0;
        for (double r : logReturns) {
            sq += (r - mean) * (r - mean);
        }
        // 样本标准差 (n-1)
        double std = Math.sqrt(sq / (WINDOW - 1));
        double annualized = std * SQRT_252;
        return FactorOutcome.of(BigDecimal.valueOf(annualized).setScale(SCALE, RM));
    }
}
