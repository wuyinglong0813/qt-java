package com.quantumtrade.dispatch.domain;

import java.time.Instant;

public record DispatchRecord(
        String signalId, String symbol, String strategyId,
        double probability, String riskLevel, String channel,
        boolean success, String errorMsg, long dispatchedAtEpochMs
) {
    public static DispatchRecord success(String signalId, String symbol, String strategyId,
                                          double prob, String riskLevel, String channel) {
        return new DispatchRecord(signalId, symbol, strategyId, prob, riskLevel, channel,
                true, null, Instant.now().toEpochMilli());
    }
    public static DispatchRecord failure(String signalId, String channel, String error) {
        return new DispatchRecord(signalId, "", "", 0, "", channel,
                false, error, Instant.now().toEpochMilli());
    }
}
