package com.quantumtrade.strategy;

import com.quantumtrade.strategy.config.FactorClientProperties;
import com.quantumtrade.strategy.config.MySqlProperties;
import com.quantumtrade.strategy.config.StrategyGenerateProperties;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
@SpringBootApplication
@EnableConfigurationProperties({
        MySqlProperties.class,
        FactorClientProperties.class,
        StrategyGenerateProperties.class
})
public class StrategyServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(StrategyServiceApplication.class, args);
    }
}
