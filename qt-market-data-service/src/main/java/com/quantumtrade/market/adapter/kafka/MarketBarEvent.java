package com.quantumtrade.market.adapter.kafka;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.quantumtrade.market.domain.MarketBar;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * 发往 Kafka topic market.bar.v1 的事件 (JSON).
 *
 * <p>字段命名严格对齐 ``contracts/avro/MarketBarV1.avsc``，
 * 等阶段 B/C 引入 Schema Registry 后可一键切换 Avro 序列化而无需改业务代码。
 */
public record MarketBarEvent(
        @JsonProperty("schemaVersion") int schemaVersion,
        @JsonProperty("traceId") String traceId,
        @JsonProperty("symbol") String symbol,
        @JsonProperty("market") String market,
        @JsonProperty("interval") String interval,
        @JsonProperty("barOpenEpochMs") long barOpenEpochMs,
        @JsonProperty("barCloseEpochMs") long barCloseEpochMs,
        @JsonProperty("open") BigDecimal open,
        @JsonProperty("high") BigDecimal high,
        @JsonProperty("low") BigDecimal low,
        @JsonProperty("close") BigDecimal close,
        @JsonProperty("preClose") BigDecimal preClose,
        @JsonProperty("volume") long volume,
        @JsonProperty("amount") BigDecimal amount,
        @JsonProperty("adjFactorForward") BigDecimal adjFactorForward,
        @JsonProperty("adjFactorBackward") BigDecimal adjFactorBackward,
        @JsonProperty("isSuspended") boolean isSuspended,
        @JsonProperty("limitUp") BigDecimal limitUp,
        @JsonProperty("limitDown") BigDecimal limitDown,
        @JsonProperty("source") String source,
        @JsonProperty("ingestEpochMs") long ingestEpochMs
) {
    public static MarketBarEvent from(MarketBar bar, String traceId) {
        Objects.requireNonNull(bar);
        long ts = bar.ts().toEpochMilli();
        return new MarketBarEvent(
                1,
                traceId == null ? "" : traceId,
                bar.symbol(),
                bar.market().name(),
                avroIntervalSymbol(bar.interval().name()),
                ts,
                ts,
                bar.open().value(),
                bar.high().value(),
                bar.low().value(),
                bar.close().value(),
                bar.preClose().value(),
                bar.volume(),
                bar.amount(),
                null, // 阶段 A 不处理复权，留到阶段 B
                null,
                bar.suspended(),
                bar.limitUp() != null ? bar.limitUp().value() : null,
                bar.limitDown() != null ? bar.limitDown().value() : null,
                bar.source(),
                bar.ingestAt().toEpochMilli()
        );
    }

    /** 把 enum 名映射到 Avro BarInterval 名（一致，但显式声明意图）。 */
    private static String avroIntervalSymbol(String enumName) {
        return enumName; // Avro Schema 已用 TICK/M1/M5/M15/M30/M60/DAILY
    }
}
