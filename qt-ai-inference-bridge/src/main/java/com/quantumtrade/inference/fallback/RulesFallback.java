package com.quantumtrade.inference.fallback;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 规则兜底评分：AI 推理不可用时，基于因子值简单加权打分。
 */
public final class RulesFallback {

    private RulesFallback() {}

    /** 简单规则：因子值 > 0 的数量占比映射到概率 */
    public static double score(Map<String, BigDecimal> factors) {
        if (factors.isEmpty()) return 0.5;
        double positive = factors.values().stream().filter(v -> v.signum() > 0).count();
        double ratio = positive / factors.size();
        return 0.4 + ratio * 0.4; // [0.4, 0.8]
    }
}
