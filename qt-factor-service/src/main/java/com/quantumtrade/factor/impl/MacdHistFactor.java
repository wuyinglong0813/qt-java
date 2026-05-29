package com.quantumtrade.factor.impl;

import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.FactorOutcome;
import com.quantumtrade.factor.domain.FactorRegistry;
import com.quantumtrade.factor.domain.HistoricalBar;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.stereotype.Component;

/**
 * MACD 柱状值 (Histogram) = DIF - DEA。
 *
 * <p>算法：
 * <ol>
 *   <li>EMA(close, 12) 与 EMA(close, 26)，alpha = 2 / (N+1)</li>
 *   <li>初始 EMA 用前 N 个 close 的简单平均</li>
 *   <li>DIF = EMA12 - EMA26</li>
 *   <li>DEA = EMA(DIF, 9)（从 DIF 序列稳定后开始平滑）</li>
 *   <li>Hist = DIF - DEA</li>
 * </ol>
 *
 * <p>窗口：理论最短 = 26 + 9 = 35 根；P0 阶段预读 60 让 EMA 充分收敛。
 * 实际可工作下限：序列至少要 26 根（DIF 才能算出第一个值，DEA 用 DIF 的第一个值简单初始化）。
 */
@Component
public class MacdHistFactor extends AbstractBarSeriesFactor {

    static final String FACTOR_ID = "macd_hist";
    static final String FACTOR_VERSION = "1.0.0";
    static final int FAST = 12;
    static final int SLOW = 26;
    static final int SIGNAL = 9;

    private static final double ALPHA_FAST = 2.0 / (FAST + 1);
    private static final double ALPHA_SLOW = 2.0 / (SLOW + 1);
    private static final double ALPHA_SIGNAL = 2.0 / (SIGNAL + 1);

    public MacdHistFactor(FactorRegistry registry) {
        super(registry.find(FACTOR_ID, FACTOR_VERSION).orElseThrow(
                () -> new IllegalStateException("factor metadata missing: " + FACTOR_ID)));
    }

    @Override
    protected FactorOutcome doCompute(BarSeries series) {
        if (series.size() < SLOW) {
            return FactorOutcome.nullWith(FactorOutcome.NullReason.INSUFFICIENT_BARS);
        }
        List<HistoricalBar> bars = series.bars();
        int n = bars.size();
        double[] closes = new double[n];
        for (int i = 0; i < n; i++) {
            closes[i] = bars.get(i).close().doubleValue();
        }

        // EMA12：从索引 FAST-1 开始有第一个 EMA（前 FAST 个 close 的平均）
        // EMA26：从索引 SLOW-1 开始有第一个 EMA
        // 我们让 EMA12 从 SLOW-1 索引也用 SMA 初始化，便于对齐
        double smaFast = 0.0, smaSlow = 0.0;
        for (int i = 0; i < SLOW; i++) {
            smaSlow += closes[i];
            if (i >= SLOW - FAST) smaFast += closes[i];
        }
        double emaFast = smaFast / FAST;
        double emaSlow = smaSlow / SLOW;
        double dif = emaFast - emaSlow;
        double dea = dif; // 用第一个 DIF 初始化

        for (int i = SLOW; i < n; i++) {
            emaFast = closes[i] * ALPHA_FAST + emaFast * (1 - ALPHA_FAST);
            emaSlow = closes[i] * ALPHA_SLOW + emaSlow * (1 - ALPHA_SLOW);
            dif = emaFast - emaSlow;
            dea = dif * ALPHA_SIGNAL + dea * (1 - ALPHA_SIGNAL);
        }

        double hist = dif - dea;
        return FactorOutcome.of(BigDecimal.valueOf(hist).setScale(SCALE, RM));
    }
}
