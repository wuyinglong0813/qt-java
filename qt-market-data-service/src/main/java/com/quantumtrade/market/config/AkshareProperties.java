package com.quantumtrade.market.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "qt.market.akshare")
public record AkshareProperties(
        @NotBlank String baseUrl,
        @Min(100) int connectTimeoutMs,
        @Min(100) int readTimeoutMs
) {
}
