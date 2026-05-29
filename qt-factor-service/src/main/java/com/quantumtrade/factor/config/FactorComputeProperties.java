package com.quantumtrade.factor.config;

import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 因子计算运行时配置。
 */
@ConfigurationProperties(prefix = "qt.factor.compute")
public final class FactorComputeProperties {

    /** 预读历史 bar 数量（覆盖最长窗口 + EMA 收敛冗余）。 */
    @Min(1)
    private int defaultLookbackBars = 60;

    /** 并发计算的最大 symbol 数；默认串行（1）。 */
    @Min(1)
    private int maxParallelSymbols = 1;

    public int getDefaultLookbackBars() { return defaultLookbackBars; }
    public void setDefaultLookbackBars(int v) { this.defaultLookbackBars = v; }

    public int getMaxParallelSymbols() { return maxParallelSymbols; }
    public void setMaxParallelSymbols(int v) { this.maxParallelSymbols = v; }
}
