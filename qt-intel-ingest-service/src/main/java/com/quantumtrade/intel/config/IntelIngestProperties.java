package com.quantumtrade.intel.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "qt.intel.ingest")
public class IntelIngestProperties {

    private int newsLimit = 10;
    private int maxSymbols = 50;

    public int getNewsLimit() { return newsLimit; }
    public void setNewsLimit(int newsLimit) { this.newsLimit = newsLimit; }
    public int getMaxSymbols() { return maxSymbols; }
    public void setMaxSymbols(int maxSymbols) { this.maxSymbols = maxSymbols; }
}
