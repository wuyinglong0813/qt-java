package com.quantumtrade.factor.impl;

import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.FactorOutcome;
import com.quantumtrade.factor.domain.FactorRegistry;
import com.quantumtrade.factor.domain.HistoricalBar;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * Wilder 14 日 RSI（Relative Strength Index）。
 *
 * <p>算法：
 * <ol>
 *   <li>对最近 N+1 个 close 计算 N 个 gain/loss</li>
 *   <li>初始 avgGain / avgLoss = 前 14 个 gain/loss 的简单平均</li>
 *   <li>Wilder 平滑：{@code avg_t = (avg_{t-1} * 13 + curr) / 14}</li>
 *   <li>RS = avgGain / avgLoss；RSI = 100 - 100 / (1 + RS)</li>
 * </ol>
 *
 * <p>边界：
 * <ul>
 *   <li>{@code avgLoss = 0}（连续 N 日全涨）→ RSI = 100，不算 DIVIDE_BY_ZERO</li>
 *   <li>{@code avgGain = 0}（连续 N 日全跌）→ RSI = 0</li>
 *   <li>{@code avgGain = 0 && avgLoss = 0}（停牌或价格不变）→ DIVIDE_BY_ZERO</li>
 * </ul>
 *
 * <p>预读窗口建议 ≥ 60（让 Wilder 平滑充分收敛）；最小可工作窗口 = 15（14 + 1）。
 */
@Component
public class Rsi14CloseFactor extends AbstractBarSeriesFactor {

    static final String FACTOR_ID = "rsi14_close";
    static final String FACTOR_VERSION = "1.0.0";
    static final int PERIOD = 14;

    public Rsi14CloseFactor(FactorRegistry registry) {
        super(registry.find(FACTOR_ID, FACTOR_VERSION).orElseThrow(
                () -> new IllegalStateException("factor metadata missing: " + FACTOR_ID)));
    }

    @Override
    protected FactorOutcome doCompute(BarSeries series) {
        if (series.size() < PERIOD + 1) {
            return FactorOutcome.nullWith(FactorOutcome.NullReason.INSUFFICIENT_BARS);
        }
        List<HistoricalBar> bars = series.bars();
        int n = bars.size();
        // 用全部历史让 Wilder 平滑收敛，提升因子稳定性。
        double[] closes = new double[n];
        for (int i = 0; i < n; i++) {
            closes[i] = bars.get(i).close().doubleValue();
        }

        // 初始 avg = 前 PERIOD 个 gain/loss 的平均
        double avgGain = 0.0;
        double avgLoss = 0.0;
        for (int i = 1; i <= PERIOD; i++) {
            double diff = closes[i] - closes[i - 1];
            if (diff > 0) avgGain += diff;
            else avgLoss += -diff;
        }
        avgGain /= PERIOD;
        avgLoss /= PERIOD;

        // Wilder 平滑：从 PERIOD+1 索引开始（即 closes[PERIOD+1]）
        for (int i = PERIOD + 1; i < n; i++) {
            double diff = closes[i] - closes[i - 1];
            double g = Math.max(0.0, diff);
            double l = Math.max(0.0, -diff);
            avgGain = (avgGain * (PERIOD - 1) + g) / PERIOD;
            avgLoss = (avgLoss * (PERIOD - 1) + l) / PERIOD;
        }

        double rsi;
        if (avgGain == 0.0 && avgLoss == 0.0) {
            return FactorOutcome.nullWith(FactorOutcome.NullReason.DIVIDE_BY_ZERO);
        }
        if (avgLoss == 0.0) {
            rsi = 100.0;
        } else if (avgGain == 0.0) {
            rsi = 0.0;
        } else {
            double rs = avgGain / avgLoss;
            rsi = 100.0 - 100.0 / (1.0 + rs);
        }
        return FactorOutcome.of(BigDecimal.valueOf(rsi).setScale(SCALE, RM));
    }
}
