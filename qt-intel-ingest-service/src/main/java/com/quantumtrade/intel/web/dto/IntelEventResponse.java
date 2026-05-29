package com.quantumtrade.intel.web.dto;

import com.quantumtrade.intel.domain.IntelEvent;
import java.time.Instant;
import java.time.ZoneId;

public class IntelEventResponse {

    private String eventId;
    private String category;
    private String source;
    private String symbol;
    private String title;
    private String observableTime;
    private String dedupHash;

    public static IntelEventResponse from(IntelEvent e) {
        IntelEventResponse r = new IntelEventResponse();
        r.eventId = e.eventId();
        r.category = e.category().name();
        r.source = e.source();
        r.symbol = e.relatedSymbols().isEmpty() ? "" : e.relatedSymbols().get(0);
        r.title = e.title();
        r.observableTime = Instant.ofEpochMilli(e.observableEpochMs())
                .atZone(ZoneId.of("Asia/Shanghai")).toString();
        r.dedupHash = e.dedupHash();
        return r;
    }

    public String getEventId() { return eventId; }
    public void setEventId(String eventId) { this.eventId = eventId; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getSource() { return source; }
    public void setSource(String source) { this.source = source; }
    public String getSymbol() { return symbol; }
    public void setSymbol(String symbol) { this.symbol = symbol; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getObservableTime() { return observableTime; }
    public void setObservableTime(String observableTime) { this.observableTime = observableTime; }
    public String getDedupHash() { return dedupHash; }
    public void setDedupHash(String dedupHash) { this.dedupHash = dedupHash; }
}
