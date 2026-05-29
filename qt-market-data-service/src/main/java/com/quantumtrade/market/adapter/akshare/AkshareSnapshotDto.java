package com.quantumtrade.market.adapter.akshare;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * 与 qt-data-adapter ``/akshare/snapshot/a-shares`` 响应对齐。
 *
 * <p>字段为 Pydantic alias 后的驼峰，String 类型表达 Decimal 避免浮点漂移。
 */
public record AkshareSnapshotDto(
        @JsonProperty("traceId") String traceId,
        @JsonProperty("source") String source,
        @JsonProperty("fetchedAtEpochMs") long fetchedAtEpochMs,
        @JsonProperty("items") List<Item> items,
        @JsonProperty("disclaimer") String disclaimer
) {
    public record Item(
            @JsonProperty("symbol") String symbol,
            @JsonProperty("market") String market,
            @JsonProperty("name") String name,
            @JsonProperty("open") String open,
            @JsonProperty("high") String high,
            @JsonProperty("low") String low,
            @JsonProperty("close") String close,
            @JsonProperty("preClose") String preClose,
            @JsonProperty("volume") long volume,
            @JsonProperty("amount") String amount,
            @JsonProperty("snapshotEpochMs") long snapshotEpochMs
    ) {
    }
}
