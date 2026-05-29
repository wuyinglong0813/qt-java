package com.quantumtrade.strategy.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record FactorContributionDto(
        String factorId,
        String factorVersion,
        double contribution,
        String humanReadable
) {
}
