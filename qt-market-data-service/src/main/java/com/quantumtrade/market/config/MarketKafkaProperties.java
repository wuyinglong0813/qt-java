package com.quantumtrade.market.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "qt.market.kafka")
public record MarketKafkaProperties(
        @NotBlank String marketBarTopic
) {
}
