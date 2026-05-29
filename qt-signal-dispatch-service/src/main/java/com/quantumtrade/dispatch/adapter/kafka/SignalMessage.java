package com.quantumtrade.dispatch.adapter.kafka;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record SignalMessage(
        @JsonProperty("signalId") String signalId,
        @JsonProperty("symbol") String symbol,
        @JsonProperty("market") String market,
        @JsonProperty("strategyId") String strategyId,
        @JsonProperty("probability") double probability,
        @JsonProperty("confidence") double confidence,
        @JsonProperty("riskLevel") String riskLevel,
        @JsonProperty("disclaimer") String disclaimer
) {}
