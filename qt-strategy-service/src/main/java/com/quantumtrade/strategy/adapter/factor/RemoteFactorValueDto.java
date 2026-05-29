package com.quantumtrade.strategy.adapter.factor;

import java.math.BigDecimal;
import java.time.LocalDate;

/** factor-service /factors/values 返回的单行 DTO。 */
public record RemoteFactorValueDto(
        String factorId,
        String factorVersion,
        String symbol,
        String market,
        String asOf,
        BigDecimal value,
        String nullReason
) {
    public boolean hasValue() {
        return value != null && (nullReason == null || nullReason.isBlank());
    }
}
