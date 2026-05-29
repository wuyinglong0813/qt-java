package com.quantumtrade.infra.money;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Objects;

/**
 * 因子值（无量纲）。scale 固定 6。
 *
 * <p>因子计算中间值用 {@link BigDecimal} 高精度运算，最终落库与跨服务传输用 {@link FactorValue} 包装。
 */
public final class FactorValue implements Comparable<FactorValue> {

    public static final int SCALE = 6;
    public static final RoundingMode ROUNDING = RoundingMode.HALF_UP;

    private final BigDecimal value;
    private final boolean isNull;

    private FactorValue(BigDecimal value, boolean isNull) {
        this.value = value;
        this.isNull = isNull;
    }

    public static FactorValue of(BigDecimal v) {
        Objects.requireNonNull(v, "因子值不能为 null，请使用 nullValue()");
        return new FactorValue(v.setScale(SCALE, ROUNDING), false);
    }

    public static FactorValue of(double v) {
        if (!Double.isFinite(v)) {
            throw new IllegalArgumentException("因子值必须有限：" + v);
        }
        return new FactorValue(BigDecimal.valueOf(v).setScale(SCALE, ROUNDING), false);
    }

    /** 表示因子计算结果为缺失（区别于 0）。 */
    public static FactorValue nullValue() {
        return new FactorValue(null, true);
    }

    public boolean isNull() {
        return isNull;
    }

    public BigDecimal value() {
        if (isNull) {
            throw new IllegalStateException("因子值为空，请先 isNull() 校验");
        }
        return value;
    }

    public double doubleValue() {
        return value().doubleValue();
    }

    @Override
    public int compareTo(FactorValue o) {
        if (this.isNull && o.isNull) {
            return 0;
        }
        if (this.isNull) {
            return -1;
        }
        if (o.isNull) {
            return 1;
        }
        return this.value.compareTo(o.value);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) {
            return true;
        }
        if (!(o instanceof FactorValue f)) {
            return false;
        }
        if (this.isNull != f.isNull) {
            return false;
        }
        if (this.isNull) {
            return true;
        }
        return value.compareTo(f.value) == 0;
    }

    @Override
    public int hashCode() {
        return isNull ? 0 : value.stripTrailingZeros().hashCode();
    }

    @Override
    public String toString() {
        return isNull ? "<null>" : value.toPlainString();
    }
}
