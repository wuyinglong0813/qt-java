package com.quantumtrade.factor.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.Map;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record FactorPreviewDto(
        String traceId,
        String symbol,
        String asOf,
        Map<String, FactorPoint> factors,
        String disclaimer
) {
    /**
     * @param value      字符串形式（前端无需精度处理）
     * @param nullReason null 时的原因；非 null 值为 null
     */
    public record FactorPoint(String value, String nullReason) {
    }
}
