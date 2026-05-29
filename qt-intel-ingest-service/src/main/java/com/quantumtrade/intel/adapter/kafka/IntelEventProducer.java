package com.quantumtrade.intel.adapter.kafka;

import com.quantumtrade.intel.domain.IntelEvent;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
public class IntelEventProducer {

    private static final Logger log = LoggerFactory.getLogger(IntelEventProducer.class);
    private final KafkaTemplate<String, Object> template;
    private final String topic;

    public IntelEventProducer(KafkaTemplate<String, Object> template,
                               @Value("${qt.intel.kafka.topic}") String topic) {
        this.template = template;
        this.topic = topic;
    }

    public void send(IntelEvent event) {
        String traceId = UUID.randomUUID().toString().replace("-", "");
        IntelEventMessage msg = IntelEventMessage.from(event, traceId);
        try {
            template.send(topic, event.eventId(), msg).get(10, TimeUnit.SECONDS);
            log.debug("published intel event: eventId={} symbol={}", event.eventId(), event.relatedSymbols());
        } catch (Exception e) {
            log.error("failed to publish intel event: eventId={} err={}", event.eventId(), e.toString());
        }
    }
}
