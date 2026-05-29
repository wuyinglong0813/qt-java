package com.quantumtrade.infra.money;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class MoneyTest {

    @Test
    @DisplayName("金额 scale 强制 2 位")
    void scaleIsFixed() {
        Money m = Money.of("100.12345");
        assertThat(m.value()).isEqualTo(new BigDecimal("100.12"));
    }

    @Test
    @DisplayName("加减法保持 scale")
    void addAndSubtract() {
        Money a = Money.of("100.01");
        Money b = Money.of("50.50");
        assertThat(a.add(b).value()).isEqualTo(new BigDecimal("150.51"));
        assertThat(a.subtract(b).value()).isEqualTo(new BigDecimal("49.51"));
    }

    @Test
    @DisplayName("equals 按数值相等而非 scale 相等")
    void equalsByValue() {
        Money a = Money.of("100.00");
        Money b = Money.of("100");
        assertThat(a).isEqualTo(b);
        assertThat(a.hashCode()).isEqualTo(b.hashCode());
    }

    @Test
    @DisplayName("null 输入抛 NPE")
    void rejectNull() {
        assertThatThrownBy(() -> Money.of((String) null)).isInstanceOf(NullPointerException.class);
        assertThatThrownBy(() -> Money.of((BigDecimal) null)).isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("价格对数收益率")
    void priceLogReturn() {
        Price a = Price.of("10.00");
        Price b = Price.of("11.00");
        BigDecimal r = a.logReturnTo(b);
        // ln(1.1) ≈ 0.0953101798
        assertThat(r.doubleValue()).isCloseTo(Math.log(1.1), org.assertj.core.data.Offset.offset(1e-6));
    }

    @Test
    @DisplayName("价格简单收益率")
    void priceSimpleReturn() {
        Price a = Price.of("10.00");
        Price b = Price.of("11.00");
        assertThat(a.simpleReturnTo(b)).isEqualByComparingTo(new BigDecimal("0.10000000"));
    }

    @Test
    @DisplayName("FactorValue 空值与有值")
    void factorValueNullable() {
        FactorValue nv = FactorValue.nullValue();
        assertThat(nv.isNull()).isTrue();
        assertThatThrownBy(nv::value).isInstanceOf(IllegalStateException.class);

        FactorValue v = FactorValue.of(0.123456789);
        assertThat(v.isNull()).isFalse();
        assertThat(v.value()).isEqualTo(new BigDecimal("0.123457"));
    }

    @Test
    @DisplayName("FactorValue 非有限值拒绝")
    void factorValueRejectsInfinity() {
        assertThatThrownBy(() -> FactorValue.of(Double.NaN)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> FactorValue.of(Double.POSITIVE_INFINITY))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
