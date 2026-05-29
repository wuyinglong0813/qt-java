package com.quantumtrade.inference.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "qt.inference")
public class InferenceBridgeProperties {
    private boolean enabled = false;
    private String baseUrl = "http://localhost:4080";
    private String modelId = "lgbm_uplift_v1";
    private String modelVersion = "0.1.0";
    private int connectTimeoutMs = 500;
    private int readTimeoutMs = 15000;
    /** 连续失败多少次后熔断 */
    private int circuitBreakerThreshold = 5;
    /** 熔断后多少秒尝试半开 */
    private int circuitBreakerRecoverySeconds = 60;

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }
    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }
    public String getModelId() { return modelId; }
    public void setModelId(String modelId) { this.modelId = modelId; }
    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }
    public int getConnectTimeoutMs() { return connectTimeoutMs; }
    public void setConnectTimeoutMs(int connectTimeoutMs) { this.connectTimeoutMs = connectTimeoutMs; }
    public int getReadTimeoutMs() { return readTimeoutMs; }
    public void setReadTimeoutMs(int readTimeoutMs) { this.readTimeoutMs = readTimeoutMs; }
    public int getCircuitBreakerThreshold() { return circuitBreakerThreshold; }
    public void setCircuitBreakerThreshold(int circuitBreakerThreshold) { this.circuitBreakerThreshold = circuitBreakerThreshold; }
    public int getCircuitBreakerRecoverySeconds() { return circuitBreakerRecoverySeconds; }
    public void setCircuitBreakerRecoverySeconds(int circuitBreakerRecoverySeconds) { this.circuitBreakerRecoverySeconds = circuitBreakerRecoverySeconds; }
}
