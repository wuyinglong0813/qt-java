package com.quantumtrade.strategy.strategies;

import com.quantumtrade.strategy.config.StrategyGenerateProperties;
import com.quantumtrade.strategy.domain.Candidate;
import com.quantumtrade.strategy.domain.Strategy;
import java.time.Instant;
import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 过滤低于最小概率阈值的候选。 */
@Component
@Order(20)
public class MinProbabilityFilterStrategy implements Strategy {

    private final StrategyGenerateProperties props;

    public MinProbabilityFilterStrategy(StrategyGenerateProperties props) {
        this.props = props;
    }

    @Override
    public String id() {
        return "min_probability_filter";
    }

    @Override
    public String version() {
        return "1.0.0";
    }

    @Override
    public List<Candidate> apply(Instant asOf, List<Candidate> input) {
        if (input == null || input.isEmpty()) {
            return List.of();
        }
        double min = props.getMinProbability();
        return input.stream().filter(c -> c.probability() >= min).toList();
    }
}
