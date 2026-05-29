package com.quantumtrade.strategy.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.quantumtrade.strategy.application.SignalGenerateService;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record GenerateResponse(
        String traceId,
        String asOf,
        int generated,
        int deleted,
        long elapsedMs,
        String disclaimer
) {
    public static GenerateResponse from(String traceId, SignalGenerateService.GenerateStats stats) {
        return new GenerateResponse(
                traceId,
                stats.asOf().toString(),
                stats.generated(),
                stats.deleted(),
                stats.elapsedMs(),
                "本数据仅供研究使用，不构成投资建议。"
        );
    }
}
