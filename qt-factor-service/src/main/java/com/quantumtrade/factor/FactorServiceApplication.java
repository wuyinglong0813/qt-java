package com.quantumtrade.factor;

import com.quantumtrade.factor.config.ClickHouseProperties;
import com.quantumtrade.factor.config.FactorComputeProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@EnableScheduling
@EnableConfigurationProperties({ClickHouseProperties.class, FactorComputeProperties.class})
public class FactorServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(FactorServiceApplication.class, args);
    }
}
