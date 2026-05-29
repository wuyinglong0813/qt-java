package com.quantumtrade.strategy.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SignalSummaryDto(
        String signalId,
        long asOfEpochMs,
        String symbol,
        String market,
        String strategyId,
        String strategyVersion,
        double probability,
        double confidence,
        String horizon,
        String riskLevel
) {
}
