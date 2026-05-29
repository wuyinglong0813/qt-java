package com.quantumtrade.market.adapter.akshare;

import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

/**
 * 与 qt-data-adapter ``/akshare/constituents/hs300`` 响应对齐。
 */
public record AkshareHs300Dto(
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
            @JsonProperty("weight") Double weight
    ) {
    }
}
