package com.quantumtrade.inference.client;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

public record PredictRequest(
        String modelId, String modelVersion,
        List<Item> items
) {
    public record Item(String symbol, String market, Map<String, BigDecimal> factors) {}
}
