package com.quantumtrade.intel.adapter.kafka;

import com.fasterxml.jackson.annotation.JsonProperty;
import com.quantumtrade.intel.domain.IntelEvent;
import java.util.List;
import java.util.Map;

/**
 * Kafka 消息格式，对齐 IntelEventV1.avsc。
 */
public record IntelEventMessage(
        @JsonProperty("schemaVersion") int schemaVersion,
        @JsonProperty("traceId") String traceId,
        @JsonProperty("eventId") String eventId,
        @JsonProperty("category") String category,
        @JsonProperty("source") String source,
        @JsonProperty("occurEpochMs") Long occurEpochMs,
        @JsonProperty("observableEpochMs") long observableEpochMs,
        @JsonProperty("relatedSymbols") List<String> relatedSymbols,
        @JsonProperty("title") String title,
        @JsonProperty("summary") String summary,
        @JsonProperty("contentRef") String contentRef,
        @JsonProperty("language") String language,
        @JsonProperty("tags") Map<String, String> tags,
        @JsonProperty("dedupHash") String dedupHash,
        @JsonProperty("ingestEpochMs") long ingestEpochMs
) {
    public static IntelEventMessage from(IntelEvent e, String traceId) {
        return new IntelEventMessage(1, traceId, e.eventId(), e.category().name(),
                e.source(), e.occurEpochMs(), e.observableEpochMs(),
                e.relatedSymbols(), e.title(), e.summary(), e.contentRef(),
                "zh-CN", e.tags(), e.dedupHash(), e.ingestEpochMs());
    }
}
