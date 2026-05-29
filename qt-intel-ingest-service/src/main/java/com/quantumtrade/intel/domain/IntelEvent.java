package com.quantumtrade.intel.domain;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 情报事件领域对象，对齐 contracts/avro/IntelEventV1.avsc。
 */
public class IntelEvent {

    public enum Category {
        ANNOUNCEMENT, NEWS, RESEARCH_REPORT, DRAGON_TIGER,
        NORTHBOUND_FLOW, MARGIN_TRADING, INDUSTRY_CHAIN, SOCIAL_MEDIA, OTHER
    }

    private final String eventId;
    private final Category category;
    private final String source;
    private final Long occurEpochMs;
    private final long observableEpochMs;
    private final List<String> relatedSymbols;
    private final String title;
    private final String summary;
    private final String contentRef;
    private final Map<String, String> tags;
    private final String dedupHash;
    private final long ingestEpochMs;

    public IntelEvent(String eventId, Category category, String source,
                       Long occurEpochMs, long observableEpochMs,
                       List<String> relatedSymbols, String title, String summary,
                       String contentRef, Map<String, String> tags,
                       String dedupHash, long ingestEpochMs) {
        this.eventId = eventId;
        this.category = category;
        this.source = source;
        this.occurEpochMs = occurEpochMs;
        this.observableEpochMs = observableEpochMs;
        this.relatedSymbols = List.copyOf(relatedSymbols);
        this.title = title;
        this.summary = summary;
        this.contentRef = contentRef;
        this.tags = Map.copyOf(tags);
        this.dedupHash = dedupHash;
        this.ingestEpochMs = ingestEpochMs;
    }

    /** 从新闻标题创建 IntelEvent */
    public static IntelEvent fromNews(String symbol, String title, String source,
                                       Long publishedAtMs, long observedMs) {
        String dedup = sha256(title);
        String eventId = "news:" + source + ":" + symbol + ":" + dedup.substring(0, 16);
        return new IntelEvent(eventId, Category.NEWS, source, publishedAtMs, observedMs,
                List.of(symbol), title, null, null, Map.of(), dedup,
                Instant.now().toEpochMilli());
    }

    private static String sha256(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes());
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            return UUID.randomUUID().toString().replace("-", "");
        }
    }

    // getters
    public String eventId() { return eventId; }
    public Category category() { return category; }
    public String source() { return source; }
    public Long occurEpochMs() { return occurEpochMs; }
    public long observableEpochMs() { return observableEpochMs; }
    public List<String> relatedSymbols() { return relatedSymbols; }
    public String title() { return title; }
    public String summary() { return summary; }
    public String contentRef() { return contentRef; }
    public Map<String, String> tags() { return tags; }
    public String dedupHash() { return dedupHash; }
    public long ingestEpochMs() { return ingestEpochMs; }
}
