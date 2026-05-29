package com.quantumtrade.inference.client;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quantumtrade.inference.config.InferenceBridgeProperties;
import com.quantumtrade.inference.fallback.CircuitBreaker;
import com.quantumtrade.inference.fallback.RulesFallback;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * AI 推理客户端（HTTP 调用 Python ai-inference :4080）。
 * 集成熔断器和规则兜底。
 */
public class InferenceClient {

    private static final Logger log = LoggerFactory.getLogger(InferenceClient.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final InferenceBridgeProperties props;
    private final CircuitBreaker cb;
    private final HttpClient http;

    public InferenceClient(InferenceBridgeProperties props) {
        this.props = props;
        this.cb = new CircuitBreaker(props.getCircuitBreakerThreshold(),
                props.getCircuitBreakerRecoverySeconds());
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(props.getConnectTimeoutMs()))
                .build();
    }

    /** 批量预测：因子向量 → 概率 + 贡献度 */
    public PredictResponse predict(List<PredictRequest.Item> items) {
        if (!props.isEnabled() || cb.isOpen()) {
            log.debug("inference degraded: enabled={} circuitOpen={}", props.isEnabled(), cb.isOpen());
            return degraded(items);
        }

        try {
            Map<String, Object> body = Map.of(
                    "model_id", props.getModelId(),
                    "model_version", props.getModelVersion(),
                    "items", items.stream().map(i -> Map.of(
                            "symbol", i.symbol(), "market", i.market(),
                            "factors", i.factors()
                    )).toList()
            );
            String json = MAPPER.writeValueAsString(body);

            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(props.getBaseUrl() + "/predict"))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofMillis(props.getReadTimeoutMs()))
                    .POST(HttpRequest.BodyPublishers.ofString(json))
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());

            if (resp.statusCode() == 200) {
                cb.recordSuccess();
                return parseResponse(MAPPER.readTree(resp.body()), items);
            }
            cb.recordFailure();
        } catch (Exception e) {
            log.warn("inference call failed: {}", e.toString());
            cb.recordFailure();
        }
        return degraded(items);
    }

    private PredictResponse degraded(List<PredictRequest.Item> items) {
        List<PredictResponse.Item> result = new ArrayList<>();
        for (var item : items) {
            double prob = RulesFallback.score(item.factors());
            result.add(new PredictResponse.Item(item.symbol(), item.market(),
                    BigDecimal.valueOf(prob), BigDecimal.valueOf(0.5), List.of()));
        }
        return new PredictResponse(props.getModelId(), props.getModelVersion(), result, 0, true);
    }

    private PredictResponse parseResponse(JsonNode root, List<PredictRequest.Item> items) {
        List<PredictResponse.Item> out = new ArrayList<>();
        JsonNode arr = root.path("items");
        for (int i = 0; i < arr.size(); i++) {
            JsonNode it = arr.get(i);
            List<PredictResponse.FactorContribution> contribs = new ArrayList<>();
            JsonNode ctbArr = it.path("contributions");
            for (int j = 0; j < ctbArr.size(); j++) {
                JsonNode c = ctbArr.get(j);
                contribs.add(new PredictResponse.FactorContribution(
                        c.path("factorId").asText(""), c.path("factorVersion").asText(""),
                        BigDecimal.valueOf(c.path("contribution").asDouble(0))));
            }
            out.add(new PredictResponse.Item(
                    it.path("symbol").asText(""), it.path("market").asText(""),
                    BigDecimal.valueOf(it.path("probability").asDouble(0.5)),
                    BigDecimal.valueOf(it.path("confidence").asDouble(0)),
                    contribs));
        }
        long latency = root.path("inferenceLatencyMs").asLong(0);
        boolean degraded = root.path("degraded").asBoolean(false);
        return new PredictResponse(
                root.path("modelId").asText(props.getModelId()),
                root.path("modelVersion").asText(props.getModelVersion()),
                out, latency, degraded);
    }
}
