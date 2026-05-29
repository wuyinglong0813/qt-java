package com.quantumtrade.infra.compliance;

import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 合规文案校验器。
 *
 * <p>用途：所有对外输出（信号说明、LLM 解释、推送内容）必须经过本校验器。命中违规词的输出必须改写或阻断。
 *
 * <p>违规词来源：
 * <ul>
 *   <li>证券业协会关于「禁止使用指令性词汇」的合规要求</li>
 *   <li>项目规约第 3 节合规红线</li>
 * </ul>
 *
 * <p>注意：本校验为字面级简单匹配，仅作为最后一道防线，复杂语义需结合 LLM 二审。
 */
public final class ComplianceWordingValidator {

    /** 违规词列表（小写比较，匹配中英文）。append-only。 */
    private static final List<String> FORBIDDEN_TERMS = Collections.unmodifiableList(Arrays.asList(
            "推荐",
            "荐股",
            "买入",
            "卖出",
            "强烈推荐",
            "立即买入",
            "全仓",
            "梭哈",
            "保证收益",
            "稳赚",
            "包赚",
            "无风险"
    ));

    /** 允许的中性同义替换提示。 */
    private static final String SUGGESTION =
            "请使用『候选标的 / 关注 / 观察 / 评估 / 辅助研究』等中性表达。";

    /** 用 \Q...\E 转义任意特殊字符，并用 | 拼接成一个正则提升匹配性能。 */
    private static final Pattern PATTERN = Pattern.compile(
            FORBIDDEN_TERMS.stream()
                    .map(t -> "\\Q" + t + "\\E")
                    .reduce((a, b) -> a + "|" + b)
                    .orElse("(?!x)x"));

    private ComplianceWordingValidator() {}

    /** 文案是否包含违规词。 */
    public static boolean containsForbidden(String text) {
        if (text == null || text.isBlank()) {
            return false;
        }
        return PATTERN.matcher(text).find();
    }

    /** 返回命中的所有违规词（按出现顺序，去重）。 */
    public static Set<String> findForbidden(String text) {
        if (text == null || text.isBlank()) {
            return Collections.emptySet();
        }
        Set<String> hits = new LinkedHashSet<>();
        for (String t : FORBIDDEN_TERMS) {
            if (text.contains(t)) {
                hits.add(t);
            }
        }
        return hits;
    }

    /**
     * 严格校验：命中违规词则抛出 {@link ComplianceViolationException}，由上层捕获后转 ErrorCode.RISK_COMPLIANCE_WORDING。
     */
    public static void requireCompliant(String text) {
        Set<String> hits = findForbidden(text);
        if (!hits.isEmpty()) {
            throw new ComplianceViolationException(hits, SUGGESTION);
        }
    }

    /** 内部异常：故意不继承 QuantumTradeException，避免循环依赖；上层捕获后转 BizException。 */
    public static final class ComplianceViolationException extends RuntimeException {
        private final Set<String> hits;
        private final String suggestion;

        public ComplianceViolationException(Set<String> hits, String suggestion) {
            super("文案包含违规词：" + hits + "；" + suggestion);
            this.hits = Collections.unmodifiableSet(hits);
            this.suggestion = suggestion;
        }

        public Set<String> hits() { return hits; }
        public String suggestion() { return suggestion; }
    }
}
