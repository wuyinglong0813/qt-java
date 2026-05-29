package com.quantumtrade.infra.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * 金额值对象（元）。
 *
 * <p>规约：scale 固定 2，舍入方式 {@link RoundingMode#HALF_UP}。
 *
 * <p>红线：业务侧禁止用 {@code double / float / BigDecimal} 直接表达金额，统一通过 {@link Money} 包装，
 * 由 {@code ArchitectureTest} 校验。
 */
public final class Money implements Comparable<Money> {

    public static final int SCALE = 2;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    public static final Money ZERO = new Money(BigDecimal.ZERO.setScale(SCALE, ROUNDING));

    private final BigDecimal value;

    private Money(BigDecimal value) {
        this.value = value;
    }

    public static Money of(BigDecimal v) {
        Objects.requireNonNull(v, "金额不能为 null");
        return new Money(v.setScale(SCALE, ROUNDING));
    }

    public static Money of(String v) {
        Objects.requireNonNull(v, "金额不能为 null");
        return new Money(new BigDecimal(v).setScale(SCALE, ROUNDING));
    }

    public static Money of(long fenOrYuan) {
        return new Money(BigDecimal.valueOf(fenOrYuan).setScale(SCALE, ROUNDING));
    }

    public BigDecimal value() {
        return value;
    }

    public Money add(Money other) {
        return new Money(value.add(other.value).setScale(SCALE, ROUNDING));
    }

    public Money subtract(Money other) {
        return new Money(value.subtract(other.value).setScale(SCALE, ROUNDING));
    }

    public Money multiply(BigDecimal multiplier) {
        Objects.requireNonNull(multiplier, "乘数不能为 null");
        return new Money(value.multiply(multiplier).setScale(SCALE, ROUNDING));
    }

    public boolean isZero() {
        return value.signum() == 0;
    }

    public boolean isPositive() {
        return value.signum() > 0;
    }

    public boolean isNegative() {
        return value.signum() < 0;
    }

    @Override
    public int compareTo(Money o) {
        return this.value.compareTo(o.value);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Money m)) {
            return false;
        }
        return value.compareTo(m.value) == 0;
    }

    @Override
    public int hashCode() {
        return value.stripTrailingZeros().hashCode();
    }

    @Override
    public String toString() {
        return value.toPlainString();
    }
}
