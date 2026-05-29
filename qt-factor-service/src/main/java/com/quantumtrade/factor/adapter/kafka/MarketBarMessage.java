package com.quantumtrade.factor.adapter.kafka;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.math.BigDecimal;

/**
 * 从 Kafka topic market.bar.v1 反序列化的 K 线消息。
 * 只声明 factor-service 需要的字段，忽略其余。
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record MarketBarMessage(
        @JsonProperty("schemaVersion") int schemaVersion,
        @JsonProperty("traceId") String traceId,
        @JsonProperty("symbol") String symbol,
        @JsonProperty("market") String market,
        @JsonProperty("interval") String interval,
        @JsonProperty("barCloseEpochMs") long barCloseEpochMs,
        @JsonProperty("open") BigDecimal open,
        @JsonProperty("high") BigDecimal high,
        @JsonProperty("low") BigDecimal low,
        @JsonProperty("close") BigDecimal close,
        @JsonProperty("preClose") BigDecimal preClose,
        @JsonProperty("volume") long volume,
        @JsonProperty("amount") BigDecimal amount,
        @JsonProperty("isSuspended") boolean isSuspended,
        @JsonProperty("source") String source
) {
}
