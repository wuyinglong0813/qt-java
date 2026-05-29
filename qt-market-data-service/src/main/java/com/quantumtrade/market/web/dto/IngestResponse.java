package com.quantumtrade.market.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.quantumtrade.market.application.BarIngestService;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record IngestResponse(
        String traceId,
        String tradeDate,
        int fetched,
        int matched,
        int inserted,
        int sent,
        long elapsedMs,
        String disclaimer
) {
    private static final String DISCLAIMER = "本数据仅供研究使用，不构成投资建议。";

    public static IngestResponse from(String traceId, BarIngestService.IngestStats s) {
        return new IngestResponse(
                traceId,
                s.tradeDate().toString(),
                s.fetched(),
                s.matched(),
                s.inserted(),
                s.sent(),
                s.elapsedMs(),
                DISCLAIMER
        );
    }
}
