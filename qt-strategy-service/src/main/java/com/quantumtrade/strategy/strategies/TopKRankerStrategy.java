package com.quantumtrade.strategy.strategies;

import com.quantumtrade.strategy.config.StrategyGenerateProperties;
import com.quantumtrade.strategy.domain.Candidate;
import com.quantumtrade.strategy.domain.Strategy;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/** 按 probability 降序取 Top-K。 */
@Component
@Order(30)
public class TopKRankerStrategy implements Strategy {

    private final StrategyGenerateProperties props;

    public TopKRankerStrategy(StrategyGenerateProperties props) {
        this.props = props;
    }

    @Override
    public String id() {
        return "top_k_ranker";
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
        return input.stream()
                .sorted(Comparator.comparingDouble(Candidate::probability).reversed())
                .limit(props.getTopK())
                .toList();
    }
}
