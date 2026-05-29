package com.quantumtrade.strategy.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "qt.strategy.inference")
public class InferenceClientProperties {

    private boolean enabled = true;
    private String baseUrl = "http://localhost:4080";
    private String modelId = "lgbm_uplift_v1";
    private String modelVersion = "0.1.0";
    private boolean llmExplainEnabled = true;
    private int connectTimeoutMs = 500;
    private int readTimeoutMs = 5000;

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public String getBaseUrl() { return baseUrl; }
    public void setBaseUrl(String baseUrl) { this.baseUrl = baseUrl; }

    public String getModelId() { return modelId; }
    public void setModelId(String modelId) { this.modelId = modelId; }

    public String getModelVersion() { return modelVersion; }
    public void setModelVersion(String modelVersion) { this.modelVersion = modelVersion; }

    public boolean isLlmExplainEnabled() { return llmExplainEnabled; }
    public void setLlmExplainEnabled(boolean llmExplainEnabled) { this.llmExplainEnabled = llmExplainEnabled; }

    public int getConnectTimeoutMs() { return connectTimeoutMs; }
    public void setConnectTimeoutMs(int connectTimeoutMs) { this.connectTimeoutMs = connectTimeoutMs; }

    public int getReadTimeoutMs() { return readTimeoutMs; }
    public void setReadTimeoutMs(int readTimeoutMs) { this.readTimeoutMs = readTimeoutMs; }
}
