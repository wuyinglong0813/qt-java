package com.quantumtrade.strategy.config;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "qt.strategy.generate")
public final class StrategyGenerateProperties {

    /** 候选生成模式：llm=纯 LLM 情感；rules=因子规则（旧版）。 */
    private String mode = "llm";

    @NotBlank
    private String strategyId = "llm_sentiment_v1";
    @NotBlank
    private String strategyVersion = "1.0.0";
    @NotBlank
    private String horizon = "T_PLUS_5";
    @Min(1)
    private int topK = 20;
    @DecimalMin("0.0")
    @DecimalMax("1.0")
    private double minProbability = 0.55;
    private double momMin = 0.01;
    private double crossMin = 0.0;
    private double rsiMin = 35.0;
    private double rsiMax = 65.0;

    /**
     * 规则模式下的因子 ID 列表，逗号分隔。支持 id@version 格式。
     * 特殊值 "*" 或 "all" 表示自动发现所有因子。
     */
    private String factorIds = "mom_20d_return,ma_cross_5_20,rsi14_close";

    /** LLM 模式：最多扫描标的数（控制 token）。 */
    private int maxLlmSymbols = 30;
    /** LLM 模式：情感原始分 [-1,1] 下限，低于此不生成候选。 */
    private double minSentimentScore = 0.1;
    /** 每只标的拉取新闻条数上限。 */
    private int newsLimit = 5;

    public String getMode() { return mode; }
    public void setMode(String mode) { this.mode = mode; }

    public boolean isLlmMode() {
        return "llm".equalsIgnoreCase(mode);
    }

    public boolean isRulesMode() {
        return "rules".equalsIgnoreCase(mode);
    }

    public String getStrategyId() { return strategyId; }
    public void setStrategyId(String strategyId) { this.strategyId = strategyId; }
    public String getStrategyVersion() { return strategyVersion; }
    public void setStrategyVersion(String strategyVersion) { this.strategyVersion = strategyVersion; }
    public String getHorizon() { return horizon; }
    public void setHorizon(String horizon) { this.horizon = horizon; }
    public int getTopK() { return topK; }
    public void setTopK(int topK) { this.topK = topK; }
    public double getMinProbability() { return minProbability; }
    public void setMinProbability(double minProbability) { this.minProbability = minProbability; }
    public double getMomMin() { return momMin; }
    public void setMomMin(double momMin) { this.momMin = momMin; }
    public double getCrossMin() { return crossMin; }
    public void setCrossMin(double crossMin) { this.crossMin = crossMin; }
    public double getRsiMin() { return rsiMin; }
    public void setRsiMin(double rsiMin) { this.rsiMin = rsiMin; }
    public double getRsiMax() { return rsiMax; }
    public void setRsiMax(double rsiMax) { this.rsiMax = rsiMax; }
    public int getMaxLlmSymbols() { return maxLlmSymbols; }
    public void setMaxLlmSymbols(int maxLlmSymbols) { this.maxLlmSymbols = maxLlmSymbols; }
    public double getMinSentimentScore() { return minSentimentScore; }
    public void setMinSentimentScore(double minSentimentScore) { this.minSentimentScore = minSentimentScore; }
    public int getNewsLimit() { return newsLimit; }
    public void setNewsLimit(int newsLimit) { this.newsLimit = newsLimit; }
    public String getFactorIds() { return factorIds; }
    public void setFactorIds(String factorIds) { this.factorIds = factorIds; }
}
