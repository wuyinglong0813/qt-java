package com.quantumtrade.market.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "qt.market.clickhouse")
public record ClickHouseProperties(
        @NotBlank String url,
        @NotBlank String user,
        String password,
        @Min(1) int poolSize,
        @Min(1) int batchSize
) {
    public ClickHouseProperties {
        if (password == null) {
            password = "";
        }
    }
}
