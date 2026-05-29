package com.quantumtrade.strategy.domain;

import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 策略责任链（Chain of Responsibility）。
 *
 * <p>按注册顺序依次执行：候选生成 → 过滤 → 排序 → 解释聚合。
 *
 * <p>失败策略：单个策略抛异常时阻断链路，避免「带病」信号流出。
 */
public final class StrategyChain {

    private static final Logger log = LoggerFactory.getLogger(StrategyChain.class);

    private final List<Strategy> strategies;

    public StrategyChain(List<Strategy> strategies) {
        this.strategies = Collections.unmodifiableList(new ArrayList<>(strategies));
    }

    public List<Candidate> execute(Instant asOf, List<Candidate> initial) {
        List<Candidate> current = initial == null ? List.of() : initial;
        for (Strategy s : strategies) {
            int before = current.size();
            current = s.apply(asOf, current);
            log.debug("[strategy-chain] {}@{} 输入={} 输出={}",
                    s.id(), s.version(), before, current == null ? 0 : current.size());
            if (current == null) {
                current = List.of();
            }
        }
        return current;
    }

    public List<Strategy> strategies() {
        return strategies;
    }
}
