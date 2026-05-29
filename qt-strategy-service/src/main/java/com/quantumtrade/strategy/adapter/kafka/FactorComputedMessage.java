package com.quantumtrade.strategy.adapter.kafka;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 从 Kafka topic factor.computed.v1 反序列化的事件。
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record FactorComputedMessage(
        @JsonProperty("schemaVersion") int schemaVersion,
        @JsonProperty("traceId") String traceId,
        @JsonProperty("asOf") String asOf,
        @JsonProperty("symbolsCount") int symbolsCount,
        @JsonProperty("factorsCount") int factorsCount,
        @JsonProperty("computedCount") int computedCount,
        @JsonProperty("elapsedMs") long elapsedMs
) {
}
