package com.quantumtrade.factor.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;

/** 因子值查询 DTO（ClickHouse factor_value 只读）。 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FactorValueDto(
        String factorId,
        String factorVersion,
        String symbol,
        String market,
        String asOf,
        BigDecimal value,
        String nullReason
) {
}
