package com.quantumtrade.strategy.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SignalDetailDto(
        String signalId,
        long asOfEpochMs,
        String symbol,
        String market,
        String strategyId,
        String strategyVersion,
        double probability,
        double confidence,
        String horizon,
        String riskLevel,
        String modelId,
        String modelVersion,
        List<FactorContributionDto> topContributions,
        List<String> keyIntelRefs,
        List<String> riskNotes,
        String llmSummary
) {
}
