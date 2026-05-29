package com.quantumtrade.strategy.strategies;

import java.time.Instant;
import java.util.List;

import com.quantumtrade.strategy.domain.Candidate;
import com.quantumtrade.strategy.domain.Strategy;

/**
 * 占位策略：原样返回，仅用于责任链骨架的单测与示例。
 *
 * <p>MVP 阶段替换为：ProbabilityRankerStrategy、LimitUpFilterStrategy、StFilterStrategy、SuspendFilterStrategy
 * 等真实实现。
 */
public class NoOpStrategy implements Strategy {

    @Override
    public String id() {
        return "no_op";
    }

    @Override
    public String version() {
        return "1.0.0";
    }

    @Override
    public List<Candidate> apply(Instant asOf, List<Candidate> input) {
        return input;
    }
}
