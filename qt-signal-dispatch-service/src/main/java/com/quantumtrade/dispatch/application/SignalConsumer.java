package com.quantumtrade.dispatch.application;

import com.quantumtrade.dispatch.adapter.kafka.SignalMessage;
import com.quantumtrade.dispatch.domain.DispatchRecord;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ConcurrentLinkedQueue;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
public class SignalConsumer {

    private static final Logger log = LoggerFactory.getLogger(SignalConsumer.class);
    private final ConcurrentLinkedQueue<DispatchRecord> history = new ConcurrentLinkedQueue<>();
    private final String webhookUrl;

    public SignalConsumer(@Value("${qt.dispatch.webhook.url:}") String webhookUrl) {
        this.webhookUrl = webhookUrl;
    }

    @KafkaListener(topics = "signal.v1", groupId = "signal-dispatch-service")
    public void onSignal(SignalMessage msg) {
        log.info("received signal: symbol={} prob={} risk={} strategy={}",
                msg.symbol(), msg.probability(), msg.riskLevel(), msg.strategyId());

        // 尝试 webhook 推送
        boolean ok = dispatchWebhook(msg);
        String channel = webhookUrl.isBlank() ? "log" : "webhook";

        DispatchRecord rec = ok
                ? DispatchRecord.success(msg.signalId(), msg.symbol(), msg.strategyId(),
                        msg.probability(), msg.riskLevel(), channel)
                : DispatchRecord.failure(msg.signalId(), channel, "webhook failed");
        history.add(rec);

        // 只保留最近 1000 条
        while (history.size() > 1000) history.poll();
    }

    private boolean dispatchWebhook(SignalMessage msg) {
        if (webhookUrl.isBlank()) {
            log.info("[dispatch] signal={} symbol={} prob={:.4f} -> log only",
                    msg.signalId(), msg.symbol(), msg.probability());
            return true;
        }
        try {
            java.net.http.HttpClient http = java.net.http.HttpClient.newHttpClient();
            String body = String.format(
                    "{\"signalId\":\"%s\",\"symbol\":\"%s\",\"prob\":%.4f,\"risk\":\"%s\"}",
                    msg.signalId(), msg.symbol(), msg.probability(), msg.riskLevel());
            var req = java.net.http.HttpRequest.newBuilder()
                    .uri(java.net.URI.create(webhookUrl))
                    .header("Content-Type", "application/json")
                    .POST(java.net.http.HttpRequest.BodyPublishers.ofString(body))
                    .timeout(java.time.Duration.ofSeconds(5))
                    .build();
            var resp = http.send(req, java.net.http.HttpResponse.BodyHandlers.ofString());
            log.info("[dispatch] webhook sent: signal={} status={}", msg.signalId(), resp.statusCode());
            return resp.statusCode() < 400;
        } catch (Exception e) {
            log.warn("[dispatch] webhook failed: signal={} err={}", msg.signalId(), e.toString());
            return false;
        }
    }

    public List<DispatchRecord> recentHistory() {
        return new ArrayList<>(history);
    }
}
