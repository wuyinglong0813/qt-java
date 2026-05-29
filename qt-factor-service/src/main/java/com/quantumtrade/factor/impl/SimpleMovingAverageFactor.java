package com.quantumtrade.factor.impl;

import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.FactorMetadata;
import com.quantumtrade.factor.domain.FactorOutcome;
import com.quantumtrade.factor.domain.HistoricalBar;
import java.math.BigDecimal;

/**
 * 简单移动平均（SMA）基础实现，子类指定窗口长度即可。
 *
 * <p>公式：{@code SMA(N) = sum(close[t-N+1..t]) / N}
 *
 * <p>边界：
 * <ul>
 *   <li>{@code series.size() < N} → INSUFFICIENT_BARS</li>
 *   <li>停牌日 close 仍参与计算（fixture 模式无停牌，真实接入后由清洗层在 ingest 阶段处理）</li>
 * </ul>
 */
abstract class SimpleMovingAverageFactor extends AbstractBarSeriesFactor {

    private final int window;

    SimpleMovingAverageFactor(FactorMetadata metadata, int window) {
        super(metadata);
        if (window <= 0) {
            throw new IllegalArgumentException("window must be > 0, got " + window);
        }
        this.window = window;
    }

    @Override
    protected final FactorOutcome doCompute(BarSeries series) {
        if (series.size() < window) {
            return FactorOutcome.nullWith(FactorOutcome.NullReason.INSUFFICIENT_BARS);
        }
        BigDecimal sum = BigDecimal.ZERO;
        for (HistoricalBar b : series.lastN(window)) {
            sum = sum.add(b.close());
        }
        BigDecimal ma = sum.divide(BigDecimal.valueOf(window), SCALE, RM);
        return FactorOutcome.of(ma);
    }
}
