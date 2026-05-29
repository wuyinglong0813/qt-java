package com.quantumtrade.strategy.adapter.kafka;

import com.quantumtrade.strategy.application.SignalGenerateService;
import java.time.LocalDate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

/**
 * 消费 factor.computed.v1 事件，自动触发信号生成。
 *
 * <p>因子计算完成后，此消费者自动调用策略链生成候选信号并落库。
 */
@Component
public class FactorComputedConsumer {

    private static final Logger log = LoggerFactory.getLogger(FactorComputedConsumer.class);

    private final SignalGenerateService generateService;

    public FactorComputedConsumer(SignalGenerateService generateService) {
        this.generateService = generateService;
    }

    @KafkaListener(topics = "${qt.strategy.kafka.factor-computed-topic}",
            groupId = "${qt.strategy.kafka.consumer-group}")
    public void onMessage(FactorComputedMessage msg) {
        log.info("received factor.computed.v1: asOf={} symbols={} factors={} computed={} trace={}",
                msg.asOf(), msg.symbolsCount(), msg.factorsCount(),
                msg.computedCount(), msg.traceId());
        try {
            LocalDate asOf = LocalDate.parse(msg.asOf());
            SignalGenerateService.GenerateStats stats = generateService.generate(asOf);
            log.info("signal generation done: asOf={} candidates={} inserted={} elapsedMs={}",
                    stats.asOf(), stats.generated(), stats.inserted(), stats.elapsedMs());
        } catch (Exception e) {
            log.error("signal generation failed: asOf={} err={}", msg.asOf(), e.toString());
        }
    }
}
