package com.quantumtrade.bff.application;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quantumtrade.bff.config.BffProperties;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * BFF 聚合服务：透传下游服务响应，短 TTL 内存缓存。
 */
@Service
public class BffService {

    private static final Logger log = LoggerFactory.getLogger(BffService.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(3)).build();
    private final BffProperties props;
    private final Map<String, CacheEntry> cache = new ConcurrentHashMap<>();

    public BffService(BffProperties props) { this.props = props; }

    /** 从下游服务获取数据（带缓存） */
    public JsonNode fetch(String cacheKey, String downstreamUrl) {
        CacheEntry entry = cache.get(cacheKey);
        if (entry != null && System.currentTimeMillis() - entry.ts < props.getCache().getTtlSeconds() * 1000L) {
            return entry.data;
        }
        try {
            HttpRequest req = HttpRequest.newBuilder().uri(URI.create(downstreamUrl))
                    .timeout(Duration.ofSeconds(10)).GET().build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() == 200) {
                JsonNode data = MAPPER.readTree(resp.body());
                cache.put(cacheKey, new CacheEntry(data, System.currentTimeMillis()));
                return data;
            }
        } catch (Exception e) {
            log.warn("BFF downstream call failed: url={} err={}", downstreamUrl, e.toString());
        }
        return entry != null ? entry.data : null; // 过期缓存兜底
    }

    private record CacheEntry(JsonNode data, long ts) {}
}
