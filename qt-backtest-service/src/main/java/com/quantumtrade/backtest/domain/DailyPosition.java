package com.quantumtrade.backtest.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

public record DailyPosition(
        LocalDate tradeDate,
        String symbol,
        BigDecimal factorValue,
        int rank,
        int signal,       // 1=long, 0=no position, -1=short
        BigDecimal entryPrice,
        BigDecimal exitPrice,
        BigDecimal pnl,
        BigDecimal returnPct
) {
}
