package com.quantumtrade.inference.client;

import java.math.BigDecimal;
import java.util.List;

public record PredictResponse(
        String modelId, String modelVersion,
        List<Item> items, long inferenceLatencyMs, boolean degraded
) {
    public record Item(String symbol, String market, BigDecimal probability,
                        BigDecimal confidence, List<FactorContribution> contributions) {}
    public record FactorContribution(String factorId, String factorVersion, BigDecimal contribution) {}
}
