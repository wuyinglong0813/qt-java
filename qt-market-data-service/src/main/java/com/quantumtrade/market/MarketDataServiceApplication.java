package com.quantumtrade.market;

import com.quantumtrade.market.config.AkshareProperties;
import com.quantumtrade.market.config.ClickHouseProperties;
import com.quantumtrade.market.config.MarketIngestProperties;
import com.quantumtrade.market.config.MarketKafkaProperties;
import com.quantumtrade.market.config.MarketScheduleProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * market-data-service 启动类。
 *
 * <p>阶段 A：AKShare 日线接入（通过 qt-data-adapter Python 网关）→ ClickHouse + Kafka market.bar.v1。
 */
@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties({
        AkshareProperties.class,
        ClickHouseProperties.class,
        MarketKafkaProperties.class,
        MarketScheduleProperties.class,
        MarketIngestProperties.class,
})
public class MarketDataServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(MarketDataServiceApplication.class, args);
    }
}
