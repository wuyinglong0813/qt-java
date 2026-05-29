package com.quantumtrade.strategy.strategies;

import com.quantumtrade.strategy.adapter.inference.InferenceClient;
import com.quantumtrade.strategy.config.InferenceClientProperties;
import com.quantumtrade.strategy.domain.Candidate;
import com.quantumtrade.strategy.domain.Strategy;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 阶段 D：DeepSeek 生成信号可解释摘要，写入 Candidate.llmSummary。 */
@Component
@Order(14)
public class LlmExplainEnricherStrategy implements Strategy {

    static final String STRATEGY_ID = "llm_explain_enricher";
    static final String VERSION = "1.0.0";

    private final InferenceClient inferenceClient;
    private final InferenceClientProperties props;

    public LlmExplainEnricherStrategy(InferenceClient inferenceClient,
                                      InferenceClientProperties props) {
        this.inferenceClient = inferenceClient;
        this.props = props;
    }

    @Override
    public String id() {
        return STRATEGY_ID;
    }

    @Override
    public String version() {
        return VERSION;
    }

    @Override
    public List<Candidate> apply(Instant asOf, List<Candidate> input) {
        if (input == null || input.isEmpty() || !props.isLlmExplainEnabled()) {
            return input == null ? List.of() : input;
        }
        List<Candidate> out = new ArrayList<>(input.size());
        for (Candidate c : input) {
            if (c.llmSummary() != null && !c.llmSummary().isBlank()) {
                out.add(c);
                continue;
            }
            String summary = inferenceClient.explain(c);
            if (summary == null || summary.isBlank()) {
                out.add(c);
            } else {
                out.add(c.withLlmSummary(summary));
            }
        }
        return out;
    }
}
