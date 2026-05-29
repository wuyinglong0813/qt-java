package com.quantumtrade.strategy.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.annotation.EnableKafka;

/**
 * Kafka 配置，仅在 qt.strategy.kafka.enabled=true（默认）时激活。
 * 测试环境可通过设置 enabled=false 跳过 Kafka 自动配置。
 */
@Configuration
@EnableKafka
@ConditionalOnProperty(name = "qt.strategy.kafka.enabled", havingValue = "true", matchIfMissing = true)
public class KafkaConfig {
}
