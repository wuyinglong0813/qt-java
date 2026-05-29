package com.quantumtrade.backtest.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "qt.backtest")
public class BacktestProperties {

    private int topK = 20;
    private int defaultLookbackBars = 60;
    private int executionDelayDays = 1;
    private int holdingPeriodDays = 1;

    public int getTopK() { return topK; }
    public void setTopK(int topK) { this.topK = topK; }
    public int getDefaultLookbackBars() { return defaultLookbackBars; }
    public void setDefaultLookbackBars(int defaultLookbackBars) { this.defaultLookbackBars = defaultLookbackBars; }
    public int getExecutionDelayDays() { return executionDelayDays; }
    public void setExecutionDelayDays(int executionDelayDays) { this.executionDelayDays = executionDelayDays; }
    public int getHoldingPeriodDays() { return holdingPeriodDays; }
    public void setHoldingPeriodDays(int holdingPeriodDays) { this.holdingPeriodDays = holdingPeriodDays; }
}
