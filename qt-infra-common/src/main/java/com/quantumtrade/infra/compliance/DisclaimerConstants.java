package com.quantumtrade.infra.compliance;

/**
 * 免责声明与合规文案常量。
 *
 * <p>红线（规约第 3 节）：
 * <ul>
 *   <li>所有对外信号 / 候选清单 / 推送必须带 {@link #DEFAULT_DISCLAIMER}</li>
 *   <li>禁止使用「推荐 / 荐股 / 买入 / 卖出」等指令性词汇，统一为「候选标的 / 辅助研究 / 风险提示」</li>
 * </ul>
 */
public final class DisclaimerConstants {

    private DisclaimerConstants() {}

    public static final String DEFAULT_DISCLAIMER =
            "本信号为辅助研究输出，不构成投资建议，决策与风险由使用者自行承担。";

    public static final String BACKTEST_DISCLAIMER =
            "历史回测结果不代表未来表现，市场环境变化可能导致策略失效，请理性评估。";

    public static final String LLM_DISCLAIMER =
            "本内容由大模型辅助生成，可能存在错漏，请勿作为投资决策唯一依据。";

    /** 推荐使用的中性表达，替代指令性词汇。 */
    public static final String NEUTRAL_TERM_CANDIDATE = "候选标的";
    public static final String NEUTRAL_TERM_RESEARCH = "辅助研究";
    public static final String NEUTRAL_TERM_RISK_NOTICE = "风险提示";
}
