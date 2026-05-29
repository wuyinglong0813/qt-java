package com.quantumtrade.strategy.adapter.inference;

import com.fasterxml.jackson.databind.JsonNode;
import com.quantumtrade.strategy.config.InferenceClientProperties;
import com.quantumtrade.strategy.domain.Candidate;
import com.quantumtrade.strategy.domain.SymbolFactorSnapshot;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;

/** HTTP 客户端：调用 Python ai-inference（/predict、/llm/explain）。 */
public class InferenceClient {

    private static final Logger log = LoggerFactory.getLogger(InferenceClient.class);

    private final RestClient restClient;
    private final InferenceClientProperties props;

    public InferenceClient(RestClient restClient, InferenceClientProperties props) {
        this.restClient = Objects.requireNonNull(restClient);
        this.props = Objects.requireNonNull(props);
    }

    public PredictOutcome predict(Instant asOf, List<Candidate> candidates,
                                  Map<String, SymbolFactorSnapshot> snapshots) {
        if (!props.isEnabled() || candidates.isEmpty()) {
            return PredictOutcome.fallback();
        }
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("modelId", props.getModelId());
        body.put("modelVersion", props.getModelVersion());
        body.put("asOfEpochMs", asOf.toEpochMilli());
        List<Map<String, Object>> items = candidates.stream()
                .map(c -> toItem(c, snapshots.get(c.symbol())))
                .toList();
        body.put("items", items);
        try {
            JsonNode root = restClient.post()
                    .uri("/predict")
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            if (root == null) {
                return PredictOutcome.fallback();
            }
            boolean degraded = root.path("degraded").asBoolean(true);
            Map<String, PredictItem> bySymbol = new HashMap<>();
            for (JsonNode item : root.path("items")) {
                String symbol = item.path("symbol").asText();
                double prob = item.path("probability").asDouble(0.5);
                double conf = item.path("confidence").asDouble(0.0);
                bySymbol.put(symbol, new PredictItem(prob, conf));
            }
            return new PredictOutcome(degraded, bySymbol);
        } catch (Exception ex) {
            log.warn("ai-inference /predict failed, fallback to rules: {}", ex.toString());
            return PredictOutcome.fallback();
        }
    }

    public SentimentOutcome scoreSentiment(String symbol, String market, List<String> headlines) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("symbol", symbol);
        body.put("market", market);
        body.put("headlines", headlines);
        try {
            JsonNode root = restClient.post()
                    .uri("/llm/sentiment")
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            if (root == null) {
                return SentimentOutcome.unavailable();
            }
            double score = root.path("score").asDouble(0.0);
            String rationale = root.path("rationale").asText("");
            return new SentimentOutcome(true, score, rationale);
        } catch (Exception ex) {
            log.warn("ai-inference /llm/sentiment failed symbol={}: {}", symbol, ex.toString());
            return SentimentOutcome.unavailable();
        }
    }

    public String explain(Candidate candidate) {
        if (!props.isLlmExplainEnabled()) {
            return "";
        }
        Map<String, Object> context = new LinkedHashMap<>();
        context.put("symbol", candidate.symbol());
        context.put("market", candidate.market().name());
        context.put("probability", candidate.probability());
        context.put("confidence", candidate.confidence());
        context.put("reasons", candidate.reasons());
        context.put("riskNotes", candidate.riskNotes());
        Map<String, Object> body = Map.of("context", context);
        try {
            JsonNode root = restClient.post()
                    .uri("/llm/explain")
                    .body(body)
                    .retrieve()
                    .body(JsonNode.class);
            if (root == null) {
                return "";
            }
            return root.path("summary").asText("");
        } catch (Exception ex) {
            log.warn("ai-inference /llm/explain failed symbol={}: {}", candidate.symbol(), ex.toString());
            return "";
        }
    }

    private static Map<String, Object> toItem(Candidate c, SymbolFactorSnapshot snap) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("symbol", c.symbol());
        item.put("market", c.market().name());
        Map<String, Double> factors = new LinkedHashMap<>();
        if (snap != null) {
            for (Map.Entry<String, BigDecimal> e : snap.factors().entrySet()) {
                factors.put(e.getKey() + "@1.0.0", e.getValue().doubleValue());
            }
        }
        item.put("factors", factors);
        return item;
    }

    public record PredictItem(double probability, double confidence) {
    }

    public record PredictOutcome(boolean degradedMode, Map<String, PredictItem> bySymbol) {
        public static PredictOutcome fallback() {
            return new PredictOutcome(true, Map.of());
        }
    }

    public record SentimentOutcome(boolean ok, double score, String rationale) {
        static SentimentOutcome unavailable() {
            return new SentimentOutcome(false, 0.0, "");
        }
    }
}
