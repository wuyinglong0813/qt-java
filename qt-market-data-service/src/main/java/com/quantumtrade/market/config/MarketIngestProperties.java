package com.quantumtrade.market.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "qt.market.ingest")
public record MarketIngestProperties(
        boolean allowIntraday
) {
}
