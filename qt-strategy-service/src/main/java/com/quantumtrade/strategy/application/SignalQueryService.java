package com.quantumtrade.strategy.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quantumtrade.infra.errors.BizException;
import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.strategy.adapter.mysql.SignalRepository;
import com.quantumtrade.strategy.config.StrategyGenerateProperties;
import com.quantumtrade.strategy.domain.SignalRecord;
import com.quantumtrade.strategy.web.dto.SignalDetailDto;
import com.quantumtrade.strategy.web.dto.SignalPageDto;
import com.quantumtrade.strategy.web.dto.SignalPayloadDto;
import com.quantumtrade.strategy.web.dto.SignalSummaryDto;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;

@Service
public class SignalQueryService {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final SignalRepository repo;
    private final StrategyGenerateProperties props;
    private final ObjectMapper mapper;

    public SignalQueryService(SignalRepository repo,
                              StrategyGenerateProperties props,
                              ObjectMapper mapper) {
        this.repo = Objects.requireNonNull(repo);
        this.props = Objects.requireNonNull(props);
        this.mapper = Objects.requireNonNull(mapper);
    }

    public SignalPageDto list(LocalDate asOfDate, int pageNo, int pageSize) {
        if (pageNo < 1) pageNo = 1;
        if (pageSize < 1) pageSize = 20;
        if (pageSize > 200) pageSize = 200;

        Long asOfEpochMs = null;
        if (asOfDate != null) {
            asOfEpochMs = asOfDate.atTime(15, 0).atZone(SHANGHAI).toInstant().toEpochMilli();
        }
        long total = repo.count(asOfEpochMs, props.getStrategyId());
        int offset = (pageNo - 1) * pageSize;
        List<SignalRecord> rows = repo.findPage(asOfEpochMs, props.getStrategyId(), offset, pageSize);
        List<SignalSummaryDto> items = rows.stream().map(this::toSummary).toList();
        return new SignalPageDto(items, new SignalPageDto.PageMetaDto(pageNo, pageSize, total));
    }

    public SignalDetailDto getDetail(String signalId) {
        SignalRecord row = repo.findBySignalId(signalId)
                .orElseThrow(() -> new BizException(ErrorCode.SYS_PARAM_INVALID,
                        "信号不存在: " + signalId));
        SignalPayloadDto payload = SignalMapper.parsePayload(row.payloadJson(), mapper);
        return new SignalDetailDto(
                row.signalId(),
                row.asOfEpochMs(),
                row.symbol(),
                row.market(),
                row.strategyId(),
                row.strategyVersion(),
                row.probability().doubleValue(),
                row.confidence().doubleValue(),
                row.horizon(),
                row.riskLevel(),
                null,
                null,
                payload.topContributions(),
                payload.keyIntelRefs(),
                payload.riskNotes(),
                payload.llmSummary()
        );
    }

    private SignalSummaryDto toSummary(SignalRecord row) {
        return new SignalSummaryDto(
                row.signalId(),
                row.asOfEpochMs(),
                row.symbol(),
                row.market(),
                row.strategyId(),
                row.strategyVersion(),
                row.probability().doubleValue(),
                row.confidence().doubleValue(),
                row.horizon(),
                row.riskLevel()
        );
    }
}
