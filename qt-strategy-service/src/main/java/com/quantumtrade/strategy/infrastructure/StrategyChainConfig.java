package com.quantumtrade.strategy.infrastructure;

import com.quantumtrade.strategy.domain.Strategy;
import com.quantumtrade.strategy.domain.StrategyChain;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class StrategyChainConfig {

    /**
     * Stage C：候选生成 → 概率过滤 → Top-K 排序。
     * 顺序由各 Strategy 的 {@code @Order} 控制。
     */
    @Bean
    public StrategyChain strategyChain(List<Strategy> strategies) {
        return new StrategyChain(strategies);
    }
}
