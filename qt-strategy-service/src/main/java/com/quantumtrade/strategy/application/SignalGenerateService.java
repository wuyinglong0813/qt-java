package com.quantumtrade.strategy.application;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.quantumtrade.infra.errors.BizException;
import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.strategy.adapter.mysql.SignalRepository;
import com.quantumtrade.strategy.config.StrategyGenerateProperties;
import com.quantumtrade.strategy.domain.Candidate;
import com.quantumtrade.strategy.domain.SignalRecord;
import com.quantumtrade.strategy.domain.StrategyChain;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

@Service
public class SignalGenerateService {

    private static final Logger log = LoggerFactory.getLogger(SignalGenerateService.class);
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final StrategyChain chain;
    private final SignalRepository repo;
    private final StrategyGenerateProperties props;
    private final ObjectMapper mapper;
    private final Clock clock;

    public SignalGenerateService(StrategyChain chain,
                                 SignalRepository repo,
                                 StrategyGenerateProperties props,
                                 ObjectMapper mapper,
                                 Clock clock) {
        this.chain = Objects.requireNonNull(chain);
        this.repo = Objects.requireNonNull(repo);
        this.props = Objects.requireNonNull(props);
        this.mapper = Objects.requireNonNull(mapper);
        this.clock = Objects.requireNonNull(clock);
    }

    public GenerateStats generate(LocalDate asOf) {
        Objects.requireNonNull(asOf);
        LocalDate today = LocalDate.now(clock.withZone(SHANGHAI));
        if (asOf.isAfter(today)) {
            throw new BizException(ErrorCode.SYS_PARAM_INVALID, "asOf 超过今日");
        }

        long start = System.currentTimeMillis();
        Instant asOfInstant = asOf.atTime(15, 0).atZone(SHANGHAI).toInstant();
        long asOfEpochMs = asOfInstant.toEpochMilli();

        List<Candidate> candidates = chain.execute(asOfInstant, List.of());
        int deleted = repo.deleteByAsOfStrategy(
                asOfEpochMs, props.getStrategyId(), props.getStrategyVersion());

        List<SignalRecord> records = candidates.stream()
                .map(c -> SignalMapper.toRecord(c, asOf, props, mapper))
                .toList();
        int inserted = repo.insertBatch(records);
        long elapsed = System.currentTimeMillis() - start;

        log.info("signal generate asOf={} candidates={} deleted={} inserted={} elapsedMs={}",
                asOf, candidates.size(), deleted, inserted, elapsed);
        return new GenerateStats(asOf, candidates.size(), deleted, inserted, elapsed);
    }

    public record GenerateStats(
            LocalDate asOf,
            int generated,
            int deleted,
            int inserted,
            long elapsedMs
    ) {
    }
}
