package com.quantumtrade.market.adapter.kafka;

import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.infra.errors.ExternalException;
import com.quantumtrade.infra.trace.TraceIdHolder;
import com.quantumtrade.market.config.MarketKafkaProperties;
import com.quantumtrade.market.domain.MarketBar;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * 发送 market.bar.v1 (JSON, 字段对齐 Avro)。
 *
 * <p>P0 阶段：JSON 序列化 + 同步 ack；阶段 B/C 切 Avro + Schema Registry。
 */
@Component
public class MarketBarProducer {

    private static final Logger log = LoggerFactory.getLogger(MarketBarProducer.class);
    private static final long SEND_TIMEOUT_SECONDS = 30L;

    private final KafkaTemplate<String, Object> template;
    private final String topic;

    public MarketBarProducer(KafkaTemplate<String, Object> template,
                             MarketKafkaProperties props) {
        this.template = Objects.requireNonNull(template);
        this.topic = Objects.requireNonNull(props.marketBarTopic());
    }

    /**
     * 同步发送一批 bar；任何一条失败立即抛 ExternalException。
     *
     * @return 实际发送条数
     */
    public int sendAll(List<MarketBar> bars) {
        if (bars == null || bars.isEmpty()) {
            return 0;
        }
        String traceId = Objects.toString(TraceIdHolder.get(), "");
        int ok = 0;
        for (MarketBar bar : bars) {
            try {
                MarketBarEvent ev = MarketBarEvent.from(bar, traceId);
                String key = bar.symbol() + ":" + bar.interval().code(); // 同 symbol+interval 落同分区，保证顺序
                ProducerRecord<String, Object> rec = new ProducerRecord<>(topic, key, ev);
                rec.headers().add("X-Trace-Id", traceId.getBytes());
                template.send(rec).get(SEND_TIMEOUT_SECONDS, TimeUnit.SECONDS);
                ok++;
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                throw new ExternalException(
                        ErrorCode.SYS_TIMEOUT, "kafka", "Kafka send interrupted", ex);
            } catch (ExecutionException ex) {
                throw new ExternalException(
                        ErrorCode.SYS_INTERNAL_ERROR, "kafka",
                        "Kafka send 失败 symbol=" + bar.symbol(),
                        ex.getCause() != null ? ex.getCause() : ex);
            } catch (TimeoutException ex) {
                throw new ExternalException(
                        ErrorCode.SYS_TIMEOUT, "kafka",
                        "Kafka send 超时 (>" + SEND_TIMEOUT_SECONDS + "s) symbol=" + bar.symbol(),
                        ex);
            }
        }
        log.info("kafka market.bar.v1 sent count={} traceId={}", ok, traceId);
        return ok;
    }
}
