package com.quantumtrade.strategy;

import static org.assertj.core.api.Assertions.assertThat;

import com.quantumtrade.strategy.domain.Strategy;
import com.quantumtrade.strategy.domain.StrategyChain;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import com.quantumtrade.strategy.adapter.factor.FactorValueClient;
import com.quantumtrade.strategy.adapter.inference.InferenceClient;

@SpringBootTest
class StrategyServiceApplicationTests {

    @Autowired StrategyChain chain;

    @MockBean FactorValueClient factorValueClient;
    @MockBean InferenceClient inferenceClient;

    @Test
    void chainContainsLlmModeStrategies() {
        assertThat(chain.strategies()).extracting(Strategy::id)
                .contains(
                        "llm_sentiment_v1",
                        "llm_explain_enricher",
                        "min_probability_filter",
                        "top_k_ranker")
                .doesNotContain("factor_rules_v1", "ml_probability_enricher");
    }
}
