package com.quantumtrade.infra.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * 价格值对象（元 / 股）。
 *
 * <p>规约：scale 固定 4（A 股最小变动 0.01，但保留 4 位以兼容因子计算的中间精度），
 * 舍入方式 {@link RoundingMode#HALF_UP}。
 *
 * <p>红线：禁止 {@code double / float} 表达价格。
 */
public final class Price implements Comparable<Price> {

    public static final int SCALE = 4;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;
    public static final Price ZERO = new Price(BigDecimal.ZERO.setScale(SCALE, ROUNDING));

    private final BigDecimal value;

    private Price(BigDecimal value) {
        this.value = value;
    }

    public static Price of(BigDecimal v) {
        Objects.requireNonNull(v, "价格不能为 null");
        return new Price(v.setScale(SCALE, ROUNDING));
    }

    public static Price of(String v) {
        Objects.requireNonNull(v, "价格不能为 null");
        return new Price(new BigDecimal(v).setScale(SCALE, ROUNDING));
    }

    public BigDecimal value() {
        return value;
    }

    /** 计算两价格的对数收益率，返回 BigDecimal（非 Price，是无量纲数）。 */
    public BigDecimal logReturnTo(Price other) {
        Objects.requireNonNull(other, "对端价格不能为 null");
        if (this.value.signum() <= 0 || other.value.signum() <= 0) {
            throw new IllegalArgumentException("价格必须为正数才能计算对数收益率");
        }
        double ratio = other.value.doubleValue() / this.value.doubleValue();
        return BigDecimal.valueOf(Math.log(ratio)).setScale(8, RoundingMode.HALF_UP);
    }

    /** 计算两价格的简单收益率 (other / this - 1)。 */
    public BigDecimal simpleReturnTo(Price other) {
        Objects.requireNonNull(other, "对端价格不能为 null");
        if (this.value.signum() == 0) {
            throw new IllegalArgumentException("基准价格不能为 0");
        }
        return other.value.divide(this.value, 8, RoundingMode.HALF_UP)
                .subtract(BigDecimal.ONE)
                .setScale(8, RoundingMode.HALF_UP);
    }

    @Override
    public int compareTo(Price o) {
        return this.value.compareTo(o.value);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof Price p)) {
            return false;
        }
        return value.compareTo(p.value) == 0;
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
