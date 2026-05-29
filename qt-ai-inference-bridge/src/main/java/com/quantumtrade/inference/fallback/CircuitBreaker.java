package com.quantumtrade.inference.fallback;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * 简易熔断器：连续失败达到阈值 → 熔断，等待恢复时间后尝试半开。
 */
public class CircuitBreaker {

    private final int threshold;
    private final long recoveryMs;
    private final AtomicInteger consecutiveFailures = new AtomicInteger(0);
    private final AtomicLong openedAt = new AtomicLong(0);
    private volatile boolean open = false;

    public CircuitBreaker(int threshold, int recoverySeconds) {
        this.threshold = threshold;
        this.recoveryMs = recoverySeconds * 1000L;
    }

    public boolean isOpen() {
        if (!open) return false;
        if (System.currentTimeMillis() - openedAt.get() > recoveryMs) {
            open = false; // 半开
            consecutiveFailures.set(0);
            return false;
        }
        return true;
    }

    public void recordSuccess() {
        consecutiveFailures.set(0);
        open = false;
    }

    public void recordFailure() {
        int failures = consecutiveFailures.incrementAndGet();
        if (failures >= threshold) {
            open = true;
            openedAt.set(System.currentTimeMillis());
        }
    }
}
