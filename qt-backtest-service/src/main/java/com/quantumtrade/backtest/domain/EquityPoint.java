package com.quantumtrade.backtest.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public record EquityPoint(
        LocalDate date,
        BigDecimal equity,
        BigDecimal dailyReturn,
        BigDecimal cumulativeReturn
) {
}
