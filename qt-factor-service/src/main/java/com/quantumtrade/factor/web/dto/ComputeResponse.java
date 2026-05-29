package com.quantumtrade.factor.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import com.quantumtrade.factor.application.FactorBatchStats;
import java.util.List;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record ComputeResponse(
        String traceId,
        String asOf,
        int symbolsCount,
        int factorsCount,
        int totalAttempted,
        int computed,
        Map<String, Integer> nulledByReason,
        int errors,
        int insertedRows,
        long elapsedMs,
        List<String> sampleNullSymbols,
        String disclaimer
) {
    private static final String DISCLAIMER = "本数据仅供研究使用，不构成投资建议。";

    public static ComputeResponse from(String traceId, FactorBatchStats s) {
        return new ComputeResponse(
                traceId,
                s.asOf().toString(),
                s.symbolsCount(),
                s.factorsCount(),
                s.totalAttempted(),
                s.computed(),
                s.nulledByReason(),
                s.errors(),
                s.insertedRows(),
                s.elapsedMs(),
                s.sampleNullSymbols(),
                DISCLAIMER
        );
    }
}
