package com.quantumtrade.strategy.domain;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 候选标的（策略链的传递对象，不可变）。
 *
 * <p>责任链中各 Strategy 通过 {@link #withProbability(double)} / {@link #withReason(String, String)}
 * 等返回新实例，保证不可变性与可追溯性。
 */
public final class Candidate {

    public enum Market { SH, SZ, BJ }

    private final String symbol;
    private final Market market;
    private final double probability;
    private final double confidence;
    private final Map<String, String> reasons;
    private final List<String> riskNotes;
    private final RiskLevel riskLevel;
    private final String llmSummary;

    public enum RiskLevel { LOW, MEDIUM, HIGH, EXTREME }

    private Candidate(String symbol, Market market, double probability, double confidence,
                      Map<String, String> reasons, List<String> riskNotes, RiskLevel riskLevel,
                      String llmSummary) {
        this.symbol = Objects.requireNonNull(symbol, "symbol 不能为空");
        this.market = Objects.requireNonNull(market, "market 不能为空");
        if (probability < 0 || probability > 1) {
            throw new IllegalArgumentException("probability 必须在 [0,1]：" + probability);
        }
        if (confidence < 0 || confidence > 1) {
            throw new IllegalArgumentException("confidence 必须在 [0,1]：" + confidence);
        }
        this.probability = probability;
        this.confidence = confidence;
        this.reasons = Collections.unmodifiableMap(new LinkedHashMap<>(reasons));
        this.riskNotes = List.copyOf(riskNotes);
        this.riskLevel = Objects.requireNonNull(riskLevel, "riskLevel 不能为空");
        this.llmSummary = llmSummary == null ? "" : llmSummary;
    }

    public static Candidate of(String symbol, Market market, double probability, double confidence) {
        return new Candidate(symbol, market, probability, confidence,
                new LinkedHashMap<>(), List.of(), RiskLevel.MEDIUM, "");
    }

    public Candidate withProbability(double newProbability) {
        return new Candidate(symbol, market, newProbability, confidence, reasons, riskNotes, riskLevel, llmSummary);
    }

    public Candidate withConfidence(double newConfidence) {
        return new Candidate(symbol, market, probability, newConfidence, reasons, riskNotes, riskLevel, llmSummary);
    }

    public Candidate withReason(String key, String value) {
        Map<String, String> merged = new LinkedHashMap<>(reasons);
        merged.put(key, value);
        return new Candidate(symbol, market, probability, confidence, merged, riskNotes, riskLevel, llmSummary);
    }

    public Candidate withRiskNote(String note) {
        List<String> merged = new ArrayList<>(riskNotes);
        merged.add(note);
        return new Candidate(symbol, market, probability, confidence, reasons,
                Collections.unmodifiableList(merged), riskLevel, llmSummary);
    }

    public Candidate withRiskLevel(RiskLevel newLevel) {
        return new Candidate(symbol, market, probability, confidence, reasons, riskNotes, newLevel, llmSummary);
    }

    public Candidate withLlmSummary(String summary) {
        return new Candidate(symbol, market, probability, confidence, reasons, riskNotes, riskLevel, summary);
    }

    public String symbol() { return symbol; }
    public Market market() { return market; }
    public double probability() { return probability; }
    public double confidence() { return confidence; }
    public Map<String, String> reasons() { return reasons; }
    public List<String> riskNotes() { return riskNotes; }
    public RiskLevel riskLevel() { return riskLevel; }
    public String llmSummary() { return llmSummary; }
}
