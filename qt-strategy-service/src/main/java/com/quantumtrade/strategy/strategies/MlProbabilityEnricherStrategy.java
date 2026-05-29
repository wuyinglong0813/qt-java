package com.quantumtrade.strategy.strategies;

import com.quantumtrade.strategy.adapter.factor.FactorValueClient;
import com.quantumtrade.strategy.adapter.inference.InferenceClient;
import com.quantumtrade.strategy.adapter.inference.InferenceClient.PredictItem;
import com.quantumtrade.strategy.adapter.inference.InferenceClient.PredictOutcome;
import com.quantumtrade.strategy.config.InferenceClientProperties;
import com.quantumtrade.strategy.domain.Candidate;
import com.quantumtrade.strategy.domain.Strategy;
import com.quantumtrade.strategy.domain.SymbolFactorSnapshot;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 阶段 D：用 LightGBM 推理结果覆盖规则概率（模型不可用时保持原值）。
 */
@Component
@Order(12)
@ConditionalOnProperty(name = "qt.strategy.inference.enabled", havingValue = "true")
public class MlProbabilityEnricherStrategy implements Strategy {

    static final String STRATEGY_ID = "ml_probability_enricher";
    static final String VERSION = "1.0.0";

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final FactorValueClient factorClient;
    private final InferenceClient inferenceClient;
    private final InferenceClientProperties props;

    public MlProbabilityEnricherStrategy(FactorValueClient factorClient,
                                           InferenceClient inferenceClient,
                                           InferenceClientProperties props) {
        this.factorClient = factorClient;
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
        if (input == null || input.isEmpty() || !props.isEnabled()) {
            return input == null ? List.of() : input;
        }
        LocalDate tradeDate = asOf.atZone(SHANGHAI).toLocalDate();
        Map<String, SymbolFactorSnapshot> snapshots =
                SymbolFactorSnapshot.fromRemoteRows(factorClient.listValues(tradeDate));
        PredictOutcome outcome = inferenceClient.predict(asOf, input, snapshots);
        if (outcome.degradedMode()) {
            return input;
        }
        List<Candidate> out = new ArrayList<>(input.size());
        for (Candidate c : input) {
            PredictItem item = outcome.bySymbol().get(c.symbol());
            if (item == null) {
                out.add(c);
                continue;
            }
            Candidate enriched = c.withProbability(item.probability())
                    .withConfidence(item.confidence())
                    .withRiskNote("ML 模型概率已覆盖规则概率（model="
                            + props.getModelId() + "@" + props.getModelVersion() + "）");
            out.add(enriched);
        }
        return out;
    }
}
