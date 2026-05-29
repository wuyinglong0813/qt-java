package com.quantumtrade.bff.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties(prefix = "qt.bff")
public class BffProperties {
    private Services services = new Services();
    private Cache cache = new Cache();

    public Services getServices() { return services; }
    public void setServices(Services services) { this.services = services; }
    public Cache getCache() { return cache; }
    public void setCache(Cache cache) { this.cache = cache; }

    public static class Services {
        private String signal = "http://localhost:3084";
        private String factor = "http://localhost:3082";
        private String backtest = "http://localhost:3085";
        private String market = "http://localhost:3081";
        public String getSignal() { return signal; }
        public void setSignal(String signal) { this.signal = signal; }
        public String getFactor() { return factor; }
        public void setFactor(String factor) { this.factor = factor; }
        public String getBacktest() { return backtest; }
        public void setBacktest(String backtest) { this.backtest = backtest; }
        public String getMarket() { return market; }
        public void setMarket(String market) { this.market = market; }
    }

    public static class Cache {
        private int ttlSeconds = 30;
        public int getTtlSeconds() { return ttlSeconds; }
        public void setTtlSeconds(int ttlSeconds) { this.ttlSeconds = ttlSeconds; }
    }
}
