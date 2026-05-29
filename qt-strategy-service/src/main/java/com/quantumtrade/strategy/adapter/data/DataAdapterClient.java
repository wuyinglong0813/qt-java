package com.quantumtrade.strategy.adapter.data;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.client.RestClient;

/** 拉取 data-adapter 新闻标题，供 LLM 情感打分。 */
public class DataAdapterClient {

    private static final Logger log = LoggerFactory.getLogger(DataAdapterClient.class);

    private final RestClient restClient;

    public DataAdapterClient(RestClient restClient) {
        this.restClient = Objects.requireNonNull(restClient);
    }

    public List<String> fetchNewsHeadlines(String symbol, int limit) {
        try {
            JsonNode root = restClient.get()
                    .uri(uri -> uri.path("/akshare/news")
                            .queryParam("symbol", symbol)
                            .queryParam("limit", limit)
                            .build())
                    .retrieve()
                    .body(JsonNode.class);
            if (root == null) {
                return List.of();
            }
            List<String> headlines = new ArrayList<>();
            for (JsonNode item : root.path("items")) {
                String title = item.path("title").asText("").trim();
                if (!title.isBlank()) {
                    headlines.add(title);
                }
            }
            return headlines;
        } catch (Exception ex) {
            log.warn("data-adapter news failed symbol={}: {}", symbol, ex.toString());
            return List.of();
        }
    }
}
