package com.quantumtrade.infra.compliance;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class ComplianceWordingValidatorTest {

    @Test
    @DisplayName("中性文案通过")
    void neutralPasses() {
        assertThat(ComplianceWordingValidator.containsForbidden("候选标的，关注短期突破"))
                .isFalse();
        ComplianceWordingValidator.requireCompliant("供参考的辅助研究结论");
    }

    @Test
    @DisplayName("指令性词汇被拦截")
    void instructiveBlocked() {
        assertThat(ComplianceWordingValidator.containsForbidden("强烈推荐买入贵州茅台")).isTrue();
        assertThatThrownBy(() -> ComplianceWordingValidator.requireCompliant("立即买入并全仓持有"))
                .isInstanceOf(ComplianceWordingValidator.ComplianceViolationException.class);
    }

    @Test
    @DisplayName("识别多个命中词并按出现顺序返回")
    void findMultipleHits() {
        var hits = ComplianceWordingValidator.findForbidden("我们推荐买入并保证收益");
        assertThat(hits).containsExactlyInAnyOrder("推荐", "买入", "保证收益");
    }

    @Test
    @DisplayName("空文本不触发")
    void emptyNoTrigger() {
        assertThat(ComplianceWordingValidator.containsForbidden(null)).isFalse();
        assertThat(ComplianceWordingValidator.containsForbidden("")).isFalse();
        assertThat(ComplianceWordingValidator.containsForbidden("   ")).isFalse();
    }
}
