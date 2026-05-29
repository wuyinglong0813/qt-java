package com.quantumtrade.strategy.application;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.quantumtrade.infra.compliance.DisclaimerConstants;
import com.quantumtrade.strategy.config.StrategyGenerateProperties;
import com.quantumtrade.strategy.domain.Candidate;
import com.quantumtrade.strategy.domain.SignalRecord;
import com.quantumtrade.strategy.web.dto.FactorContributionDto;
import com.quantumtrade.strategy.web.dto.SignalPayloadDto;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Candidate → SignalRecord 映射与 payload JSON 构建。 */
final class SignalMapper {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final DateTimeFormatter ID_DATE = DateTimeFormatter.BASIC_ISO_DATE;

    private SignalMapper() {
    }

    static SignalRecord toRecord(Candidate c,
                                 LocalDate asOf,
                                 StrategyGenerateProperties props,
                                 ObjectMapper mapper) {
        long asOfEpochMs = asOf.atTime(15, 0).atZone(SHANGHAI).toInstant().toEpochMilli();
        String signalId = buildSignalId(props.getStrategyId(), asOf, c.symbol());
        String payloadJson = buildPayloadJson(c, mapper);
        return new SignalRecord(
                signalId,
                asOfEpochMs,
                c.symbol(),
                c.market().name(),
                props.getStrategyId(),
                props.getStrategyVersion(),
                bd(c.probability()),
                bd(c.confidence()),
                props.getHorizon(),
                c.riskLevel().name(),
                DisclaimerConstants.DEFAULT_DISCLAIMER,
                payloadJson
        );
    }

    static String buildSignalId(String strategyId, LocalDate asOf, String symbol) {
        String datePart = asOf.format(ID_DATE);
        return strategyId + "-" + datePart + "-" + symbol;
    }

    static SignalPayloadDto parsePayload(String json, ObjectMapper mapper) {
        if (json == null || json.isBlank()) {
            return new SignalPayloadDto(List.of(), List.of(), List.of(), null);
        }
        try {
            return mapper.readValue(json, SignalPayloadDto.class);
        } catch (JsonProcessingException ex) {
            return new SignalPayloadDto(List.of(), List.of(), List.of(), null);
        }
    }

    private static String buildPayloadJson(Candidate c, ObjectMapper mapper) {
        List<FactorContributionDto> contribs = new ArrayList<>();
        double idx = 0;
        for (Map.Entry<String, String> e : c.reasons().entrySet()) {
            double contribution = Math.max(-1, Math.min(1, 0.2 + idx * 0.1));
            contribs.add(new FactorContributionDto(
                    e.getKey(), "1.0.0", contribution,
                    "因子值=" + e.getValue()));
            idx += 0.05;
        }
        String llm = c.llmSummary();
        if (llm != null && llm.isBlank()) {
            llm = null;
        }
        SignalPayloadDto payload = new SignalPayloadDto(contribs, c.riskNotes(), List.of(), llm);
        try {
            return mapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            return "{}";
        }
    }

    private static BigDecimal bd(double v) {
        return BigDecimal.valueOf(v).setScale(6, RoundingMode.HALF_UP);
    }
}
