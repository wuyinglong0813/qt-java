package com.quantumtrade.market.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.quantumtrade.market.application.BarIngestService;
import java.util.List;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record BackfillResponse(
        String traceId,
        String from,
        String to,
        int tradingDays,
        int daysOk,
        int totalInserted,
        int totalSent,
        List<String> failures,
        long elapsedMs,
        String disclaimer
) {
    private static final String DISCLAIMER = "本数据仅供研究使用，不构成投资建议。";

    public static BackfillResponse from(String traceId, BarIngestService.BackfillStats s) {
        return new BackfillResponse(
                traceId,
                s.from().toString(),
                s.to().toString(),
                s.tradingDays(),
                s.daysOk(),
                s.totalInserted(),
                s.totalSent(),
                s.failures(),
                s.elapsedMs(),
                DISCLAIMER
        );
    }
}
