package com.quantumtrade.intel.adapter.dataadapter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * HTTP 客户端，调用 Python data-adapter 获取新闻。
 */
@Component
public class DataAdapterClient {

    private static final Logger log = LoggerFactory.getLogger(DataAdapterClient.class);
    private static final ObjectMapper MAPPER = new ObjectMapper();

    private final HttpClient http;
    private final String baseUrl;
    private final int connectTimeoutMs;
    private final int readTimeoutMs;

    public DataAdapterClient(@Value("${qt.intel.data-adapter.base-url}") String baseUrl,
                              @Value("${qt.intel.data-adapter.connect-timeout-ms}") int connectTimeoutMs,
                              @Value("${qt.intel.data-adapter.read-timeout-ms}") int readTimeoutMs) {
        this.baseUrl = baseUrl;
        this.connectTimeoutMs = connectTimeoutMs;
        this.readTimeoutMs = readTimeoutMs;
        this.http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(connectTimeoutMs))
                .build();
    }

    public record NewsItem(String title, Long publishedAtEpochMs, String source) {}

    /** 获取单只股票的新闻标题列表 */
    public List<NewsItem> fetchNews(String symbol, int limit) {
        try {
            String url = baseUrl + "/akshare/news?symbol=" + symbol + "&limit=" + limit;
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofMillis(readTimeoutMs))
                    .GET().build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) {
                log.warn("data-adapter returned HTTP {} for symbol={}", resp.statusCode(), symbol);
                return List.of();
            }
            JsonNode root = MAPPER.readTree(resp.body());
            JsonNode items = root.path("items");
            List<NewsItem> result = new ArrayList<>();
            for (JsonNode item : items) {
                String title = item.path("title").asText(null);
                if (title == null || title.isBlank()) continue;
                Long publishedAt = item.has("publishedAtEpochMs") && !item.get("publishedAtEpochMs").isNull()
                        ? item.get("publishedAtEpochMs").asLong() : null;
                String src = item.path("source").asText("eastmoney");
                result.add(new NewsItem(title, publishedAt, src));
            }
            return result;
        } catch (Exception e) {
            log.error("data-adapter fetch failed for symbol={}: {}", symbol, e.toString());
            return List.of();
        }
    }

    /** 获取 HS300 成分股列表 */
    public List<String> fetchHs300Symbols() {
        try {
            String url = baseUrl + "/akshare/constituents/hs300";
            HttpRequest req = HttpRequest.newBuilder()
                    .uri(URI.create(url))
                    .timeout(Duration.ofMillis(readTimeoutMs))
                    .GET().build();
            HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
            if (resp.statusCode() != 200) return List.of();
            JsonNode root = MAPPER.readTree(resp.body());
            JsonNode symbols = root.path("symbols");
            List<String> result = new ArrayList<>();
            for (JsonNode s : symbols) {
                String code = s.asText(null);
                if (code != null && !code.isBlank()) result.add(code);
            }
            return result;
        } catch (Exception e) {
            log.error("fetch HS300 constituents failed: {}", e.toString());
            return List.of();
        }
    }
}
