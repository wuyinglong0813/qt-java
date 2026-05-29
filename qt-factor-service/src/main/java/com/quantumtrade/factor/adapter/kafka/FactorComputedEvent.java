package com.quantumtrade.factor.adapter.kafka;

import com.fasterxml.jackson.annotation.JsonProperty;

/**
 * 发往 Kafka topic factor.computed.v1 的事件。
 * 策略服务消费此事件后自动触发信号生成。
 */
public record FactorComputedEvent(
        @JsonProperty("schemaVersion") int schemaVersion,
        @JsonProperty("traceId") String traceId,
        @JsonProperty("asOf") String asOf,
        @JsonProperty("symbolsCount") int symbolsCount,
        @JsonProperty("factorsCount") int factorsCount,
        @JsonProperty("computedCount") int computedCount,
        @JsonProperty("elapsedMs") long elapsedMs
) {
    public static FactorComputedEvent of(String traceId, String asOf,
                                          int symbolsCount, int factorsCount,
                                          int computedCount, long elapsedMs) {
        return new FactorComputedEvent(1, traceId, asOf,
                symbolsCount, factorsCount, computedCount, elapsedMs);
    }
}
