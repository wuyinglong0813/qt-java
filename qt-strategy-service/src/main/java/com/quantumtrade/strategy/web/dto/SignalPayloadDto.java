package com.quantumtrade.strategy.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SignalPayloadDto(
        List<FactorContributionDto> topContributions,
        List<String> riskNotes,
        List<String> keyIntelRefs,
        String llmSummary
) {
}
