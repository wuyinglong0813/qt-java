package com.quantumtrade.backtest.infrastructure;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.math.BigDecimal;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * HTTP 客户端，调用 factor-service 批量计算因子值。
 */
@Component
public class FactorComputeClient {

    private static final Logger log = LoggerFactory.getLogger(FactorComputeClient.class);
    private static final ObjectMapper MAPPER = new ObjectMapper().findAndRegisterModules();

    private final HttpClient http;
    private final String baseUrl;
    private final int readTimeoutMs;

    public FactorComputeClient(@Value("${qt.backtest.factor.base-url}") String baseUrl,
                                @Value("${qt.backtest.factor.read-timeout-ms}") int readTimeoutMs,
                                @Value("${qt.backtest.factor.connect-timeout-ms}") int connectTimeoutMs) {
        this.baseUrl = baseUrl;
        this.readTimeoutMs = readTimeoutMs;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
    }

    /** 触发因子批量计算并返回落库的行数。 */
    public int triggerCompute(LocalDate asOf, List<String> symbols, List<String> factorIds) {
        try {
            String body = MAPPER.writeValueAsString(Map.of(
                    "asOf", asOf.toString(),
                    "symbols", symbols,
                    "factorIds", factorIds
            ));
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/factors/compute"))
                    .header("Content-Type", "application/json")
                    .timeout(Duration.ofMillis(readTimeoutMs))
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200) {
                Map<String, Object> result = MAPPER.readValue(resp.body(),
                        new TypeReference<>() {});
                Object computed = result.get("computed");
                return computed instanceof Number n ? n.intValue() : 0;
            }
            log.warn("factor compute returned HTTP {} for asOf={}", resp.statusCode(), asOf);
            return 0;
        } catch (Exception e) {
            log.error("factor compute failed for asOf={}: {}", asOf, e.toString());
            return 0;
        }
    }

    /** 查询已落库的因子值。返回 symbol → (factorId → value) */
    public List<FactorValueRow> queryValues(LocalDate asOf) {
        try {
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(baseUrl + "/factors/values?asOf=" + asOf))
                    .timeout(Duration.ofMillis(readTimeoutMs))
                    .GET().build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return List.of();

            Map<String, Object> body = MAPPER.readValue(resp.body(), new TypeReference<>() {});
            @SuppressWarnings("unchecked")
            List<Map<String, Object>> data = (List<Map<String, Object>>) body.get("data");
            if (data == null) return List.of();

            return data.stream().map(m -> new FactorValueRow(
                    (String) m.get("factorId"),
                    (String) m.get("symbol"),
                    m.get("value") != null ? new BigDecimal(m.get("value").toString()) : null
            )).toList();
        } catch (Exception e) {
            log.error("factor query failed for asOf={}: {}", asOf, e.toString());
            return List.of();
        }
    }

    public record FactorValueRow(String factorId, String symbol, BigDecimal value) {}
}
