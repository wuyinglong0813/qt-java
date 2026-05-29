package com.quantumtrade.strategy.domain;

import java.math.BigDecimal;

/** 持久化信号记录（对应 t_signal + payload JSON）。 */
public record SignalRecord(
        String signalId,
        long asOfEpochMs,
        String symbol,
        String market,
        String strategyId,
        String strategyVersion,
        BigDecimal probability,
        BigDecimal confidence,
        String horizon,
        String riskLevel,
        String disclaimer,
        String payloadJson
) {
}
