package com.quantumtrade.strategy.adapter.factor;

import com.fasterxml.jackson.databind.JsonNode;
import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.infra.errors.ExternalException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.springframework.web.client.RestClient;

/** HTTP 客户端：读取 factor-service 已落库因子矩阵。 */
public class FactorValueClient {

    private static final String SUCCESS = "SUCCESS";

    private final RestClient restClient;

    public FactorValueClient(RestClient restClient) {
        this.restClient = Objects.requireNonNull(restClient);
    }

    public List<RemoteFactorValueDto> listValues(LocalDate asOf) {
        Objects.requireNonNull(asOf);
        JsonNode root = restClient.get()
                .uri(uri -> uri.path("/factors/values").queryParam("asOf", asOf.toString()).build())
                .retrieve()
                .body(JsonNode.class);
        if (root == null || !SUCCESS.equals(root.path("code").asText())) {
            throw new ExternalException(ErrorCode.SYS_INTERNAL_ERROR, "factor-service",
                    "factor values 查询失败: " + (root == null ? "empty body" : root.path("message").asText()));
        }
        JsonNode data = root.path("data");
        if (!data.isArray()) {
            return List.of();
        }
        return parseArray(data);
    }

    private static List<RemoteFactorValueDto> parseArray(JsonNode data) {
        return java.util.stream.StreamSupport.stream(data.spliterator(), false)
                .map(FactorValueClient::parseOne)
                .toList();
    }

    private static RemoteFactorValueDto parseOne(JsonNode n) {
        BigDecimal value = n.path("value").isNull() || n.path("value").isMissingNode()
                ? null
                : n.path("value").decimalValue();
        String nullReason = n.path("nullReason").asText(null);
        if (nullReason != null && nullReason.isBlank()) {
            nullReason = null;
        }
        return new RemoteFactorValueDto(
                n.path("factorId").asText(),
                n.path("factorVersion").asText("1.0.0"),
                n.path("symbol").asText(),
                n.path("market").asText(),
                n.path("asOf").asText(),
                value,
                nullReason
        );
    }
}
