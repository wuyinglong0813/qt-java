package com.quantumtrade.factor.config;

import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * ClickHouse 连接配置（factor-service 读 market_bar / 写 factor_value）。
 */
@ConfigurationProperties(prefix = "qt.factor.clickhouse")
public final class ClickHouseProperties {

    @NotBlank
    private String url;

    @NotBlank
    private String user = "default";

    private String password = "";

    @Min(1)
    private int poolSize = 4;

    @Min(1)
    private int batchSize = 500;

    public String getUrl() { return url; }
    public void setUrl(String url) { this.url = url; }

    public String getUser() { return user; }
    public void setUser(String user) { this.user = user; }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }

    public int getPoolSize() { return poolSize; }
    public void setPoolSize(int poolSize) { this.poolSize = poolSize; }

    public int getBatchSize() { return batchSize; }
    public void setBatchSize(int batchSize) { this.batchSize = batchSize; }
}
