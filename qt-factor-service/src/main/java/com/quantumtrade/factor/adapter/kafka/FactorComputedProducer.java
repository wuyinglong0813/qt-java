package com.quantumtrade.factor.adapter.kafka;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * 发布 factor.computed.v1 事件，通知下游策略服务因子计算已完成。
 */
@Component
public class FactorComputedProducer {

    private static final Logger log = LoggerFactory.getLogger(FactorComputedProducer.class);

    private final KafkaTemplate<String, Object> template;
    private final String topic;

    public FactorComputedProducer(KafkaTemplate<String, Object> template,
                                   @Value("${qt.factor.kafka.factor-computed-topic}") String topic) {
        this.template = template;
        this.topic = topic;
    }

    public void send(FactorComputedEvent event) {
        try {
            template.send(topic, event.asOf(), event).get(10, java.util.concurrent.TimeUnit.SECONDS);
            log.info("published factor.computed.v1: asOf={} symbols={} factors={} computed={}",
                    event.asOf(), event.symbolsCount(), event.factorsCount(), event.computedCount());
        } catch (Exception e) {
            log.error("failed to publish factor.computed.v1: asOf={} err={}",
                    event.asOf(), e.toString());
        }
    }
}
