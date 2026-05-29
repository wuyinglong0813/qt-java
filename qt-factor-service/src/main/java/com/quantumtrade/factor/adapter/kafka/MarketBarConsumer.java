package com.quantumtrade.factor.adapter.kafka;

import com.quantumtrade.factor.application.FactorBatchStats;
import com.quantumtrade.factor.application.FactorComputeService;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * 消费 market.bar.v1 行情数据，自动触发因子计算。
 *
 * <p>策略：按 asOf 日期收集 symbol，使用 5 秒防抖——最后一条 bar 到达 5 秒后触发批量计算。
 * 这避免了需要预先知道"所有 symbol 已到齐"的复杂性。
 */
@Component
public class MarketBarConsumer {

    private static final Logger log = LoggerFactory.getLogger(MarketBarConsumer.class);
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final long DEBOUNCE_SECONDS = 5;

    private final FactorComputeService computeService;
    private final FactorComputedProducer computedProducer;
    private final ConcurrentHashMap<LocalDate, Set<String>> buffer = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<LocalDate, Long> lastArrivalMs = new ConcurrentHashMap<>();
    private final ScheduledExecutorService scheduler = Executors.newSingleThreadScheduledExecutor(r -> {
        Thread t = new Thread(r, "factor-compute-trigger");
        t.setDaemon(true);
        return t;
    });

    public MarketBarConsumer(FactorComputeService computeService,
                              FactorComputedProducer computedProducer) {
        this.computeService = computeService;
        this.computedProducer = computedProducer;
        // 每秒检查是否需要触发计算
        scheduler.scheduleWithFixedDelay(this::checkAndTrigger, DEBOUNCE_SECONDS,
                DEBOUNCE_SECONDS, TimeUnit.SECONDS);
    }

    @KafkaListener(topics = "${qt.factor.kafka.market-bar-topic}", groupId = "${qt.factor.kafka.consumer-group}")
    public void onMessage(MarketBarMessage msg) {
        if (msg.isSuspended()) return; // 停牌股跳过

        LocalDate asOf = Instant.ofEpochMilli(msg.barCloseEpochMs())
                .atZone(SHANGHAI).toLocalDate();

        buffer.computeIfAbsent(asOf, k -> ConcurrentHashMap.newKeySet()).add(msg.symbol());
        lastArrivalMs.put(asOf, System.currentTimeMillis());

        log.debug("buffered bar: symbol={} asOf={} totalSymbols={}",
                msg.symbol(), asOf, buffer.get(asOf).size());
    }

    private void checkAndTrigger() {
        long now = System.currentTimeMillis();
        for (LocalDate asOf : buffer.keySet()) {
            Long lastMs = lastArrivalMs.get(asOf);
            if (lastMs != null && (now - lastMs) >= DEBOUNCE_SECONDS * 1000) {
                Set<String> symbols = buffer.remove(asOf);
                lastArrivalMs.remove(asOf);
                if (symbols != null && !symbols.isEmpty()) {
                    triggerCompute(asOf, symbols);
                }
            }
        }
    }

    private void triggerCompute(LocalDate asOf, Set<String> symbols) {
        String traceId = UUID.randomUUID().toString().replace("-", "");
        log.info("triggering factor compute: asOf={} symbols={} trace={}",
                asOf, symbols.size(), traceId);
        try {
            FactorBatchStats stats = computeService.compute(asOf,
                    symbols.stream().sorted().toList(), Collections.emptyList());
            computedProducer.send(FactorComputedEvent.of(traceId, asOf.toString(),
                    stats.symbolsCount(), stats.factorsCount(),
                    stats.computed(), stats.elapsedMs()));
            log.info("factor compute done: asOf={} computed={}/{}, factors={}, elapsedMs={}",
                    asOf, stats.computed(), stats.totalAttempted(),
                    stats.factorsCount(), stats.elapsedMs());
        } catch (Exception e) {
            log.error("factor compute failed: asOf={} symbols={} err={}",
                    asOf, symbols.size(), e.toString());
        }
    }
}
