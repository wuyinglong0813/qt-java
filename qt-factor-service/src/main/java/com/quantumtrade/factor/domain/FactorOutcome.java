package com.quantumtrade.factor.domain;

import com.quantumtrade.infra.money.FactorValue;
import java.math.BigDecimal;
import java.util.Objects;

/**
 * 单次因子计算结果。
 *
 * <p>区分两种 null：
 * <ul>
 *   <li>"数据不足"（INSUFFICIENT_BARS / SUSPENDED）：业务上预期，不算异常</li>
 *   <li>"计算异常"（DIVIDE_BY_ZERO / OVERFLOW）：算法边界情况，需要监控</li>
 * </ul>
 *
 * <p>{@code value} 与 {@code nullReason} 互斥：value 非空 → nullReason 必空。
 */
public record FactorOutcome(BigDecimal value, NullReason nullReason) {

    public FactorOutcome {
        if (value != null && nullReason != null) {
            throw new IllegalArgumentException("value 与 nullReason 不能同时非空");
        }
        if (value == null && nullReason == null) {
            throw new IllegalArgumentException("value 与 nullReason 不能同时为空");
        }
    }

    /** 正常值。 */
    public static FactorOutcome of(BigDecimal value) {
        return new FactorOutcome(Objects.requireNonNull(value), null);
    }

    /** Null 值（带原因）。 */
    public static FactorOutcome nullWith(NullReason reason) {
        return new FactorOutcome(null, Objects.requireNonNull(reason));
    }

    public boolean isNull() { return value == null; }

    /** 转换为基础设施 FactorValue（用于持久化）。 */
    public FactorValue toFactorValue() {
        return isNull() ? FactorValue.nullValue() : FactorValue.of(value);
    }

    /** Null 原因枚举。 */
    public enum NullReason {
        /** 历史 bar 数量小于因子窗口要求。 */
        INSUFFICIENT_BARS,
        /** 标的当日停牌；价格/量为 0 或不可靠。 */
        SUSPENDED,
        /** 分母为零（如 RSI 在连续涨/跌 N 日）。 */
        DIVIDE_BY_ZERO,
        /** 计算溢出（理论上不可能但保留口子）。 */
        OVERFLOW,
        /** 未分类异常；记录到 log 但不阻断批次。 */
        UNKNOWN
    }
}
