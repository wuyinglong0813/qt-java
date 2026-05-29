package com.quantumtrade.factor.expression;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.FactorMetadata;
import com.quantumtrade.factor.domain.FactorOutcome;
import com.quantumtrade.factor.domain.HistoricalBar;
import com.quantumtrade.factor.impl.ExpressionFactorComputer;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class ExprEvaluatorTest {

    private static BarSeries series(double... closes) {
        List<HistoricalBar> bars = new ArrayList<>();
        LocalDate d = LocalDate.of(2026, 5, 1);
        for (double c : closes) {
            BigDecimal bd = BigDecimal.valueOf(c).setScale(4, RoundingMode.HALF_UP);
            bars.add(new HistoricalBar("600519", d, bd, bd, bd, bd,
                    1_000_000L, bd.multiply(BigDecimal.valueOf(1_000_000L)), false));
            d = d.plusDays(1);
        }
        return new BarSeries("600519", bars);
    }

    private BigDecimal eval(String expr, BarSeries series) {
        ExprNode node = new ExprParser(ExprLexer.tokenize(expr)).parse();
        EvalContext ctx = new EvalContext(series, series.size() - 1);
        return node.evaluate(ctx);
    }

    private ExpressionFactorComputer computer(String expr) {
        ExprNode node = new ExprParser(ExprLexer.tokenize(expr)).parse();
        FactorMetadata metadata = testMetadata("test_expr");
        return new ExpressionFactorComputer(metadata, node);
    }

    private static FactorMetadata testMetadata(String id) {
        return new FactorMetadata(id, "1.0.0", "price_volume", "test", "test",
                "draft", "5d", "daily", "low", true, "drop",
                "test economic logic", List.of("test"),
                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 1), Map.of("expression", "test"));
    }

    // ---- basic field access ----

    @Test
    void closeField() {
        BarSeries s = series(10.0, 10.5, 11.0, 10.8, 11.2);
        BigDecimal result = eval("close", s);
        assertThat(result.doubleValue()).isCloseTo(11.2, within(0.01));
    }

    @Test
    void refOneDayAgo() {
        BarSeries s = series(10.0, 10.5, 11.0);
        BigDecimal result = eval("ref(close, 1)", s);
        assertThat(result.doubleValue()).isCloseTo(10.5, within(0.01));
    }

    // ---- moving average ----

    @Test
    void ma3() {
        BarSeries s = series(10.0, 20.0, 30.0);
        // (10+20+30)/3 = 20
        BigDecimal result = eval("ma(close, 3)", s);
        assertThat(result.doubleValue()).isCloseTo(20.0, within(0.01));
    }

    @Test
    void ma5_insufficientBars() {
        BarSeries s = series(10.0, 20.0, 30.0); // only 3 bars, need 5
        ExpressionFactorComputer c = computer("ma(close, 5)");
        FactorOutcome outcome = c.computeOutcome(Instant.now(), s, Map.of());
        assertThat(outcome.isNull()).isTrue();
        assertThat(outcome.nullReason()).isEqualTo(FactorOutcome.NullReason.INSUFFICIENT_BARS);
    }

    // ---- consecutive up/down ----

    @Test
    void consecutiveUp3_allUp() {
        BarSeries s = series(10.0, 10.5, 11.0, 11.5);
        BigDecimal result = eval("consecutive_up(3)", s);
        assertThat(result.doubleValue()).isCloseTo(1.0, within(0.01));
    }

    @Test
    void consecutiveUp3_notAllUp() {
        BarSeries s = series(10.0, 10.5, 9.0, 11.0);
        BigDecimal result = eval("consecutive_up(3)", s);
        assertThat(result.doubleValue()).isCloseTo(0.0, within(0.01));
    }

    @Test
    void consecutiveDown3_allDown() {
        BarSeries s = series(15.0, 14.0, 13.0, 12.0);
        BigDecimal result = eval("consecutive_down(3)", s);
        assertThat(result.doubleValue()).isCloseTo(1.0, within(0.01));
    }

    // ---- ROC ----

    @Test
    void roc2() {
        BarSeries s = series(100.0, 102.0, 105.0);
        // (105 - 100) / 100 = 0.05
        BigDecimal result = eval("roc(close, 2)", s);
        assertThat(result.doubleValue()).isCloseTo(0.05, within(0.001));
    }

    // ---- delta ----

    @Test
    void delta2() {
        BarSeries s = series(100.0, 102.0, 105.0);
        // 105 - 100 = 5
        BigDecimal result = eval("delta(close, 2)", s);
        assertThat(result.doubleValue()).isCloseTo(5.0, within(0.01));
    }

    // ---- std ----

    @Test
    void std3() {
        BarSeries s = series(10.0, 20.0, 30.0);
        BigDecimal result = eval("std(close, 3)", s);
        // mean=20, variance=((10-20)^2+(20-20)^2+(30-20)^2)/3 = 200/3, std≈8.165
        assertThat(result.doubleValue()).isCloseTo(8.165, within(0.01));
    }

    // ---- max / min ----

    @Test
    void max3() {
        BarSeries s = series(10.0, 25.0, 20.0);
        assertThat(eval("max(close, 3)", s).doubleValue()).isCloseTo(25.0, within(0.01));
    }

    @Test
    void min3() {
        BarSeries s = series(10.0, 25.0, 20.0);
        assertThat(eval("min(close, 3)", s).doubleValue()).isCloseTo(10.0, within(0.01));
    }

    // ---- sum ----

    @Test
    void sum3() {
        BarSeries s = series(10.0, 20.0, 30.0);
        assertThat(eval("sum(close, 3)", s).doubleValue()).isCloseTo(60.0, within(0.01));
    }

    // ---- ln / abs ----

    @Test
    void ln() {
        BarSeries s = series(1.0, 2.0, 7.389); // e^2 ≈ 7.389, ln ≈ 2.0
        assertThat(eval("ln(close)", s).doubleValue()).isCloseTo(2.0, within(0.01));
    }

    @Test
    void abs() {
        BarSeries s = series(10.0, 20.0, -5.0);
        assertThat(eval("abs(close)", s).doubleValue()).isCloseTo(5.0, within(0.01));
    }

    // ---- comparisons ----

    @Test
    void comparisonGt_true() {
        BarSeries s = series(10.0, 10.0, 15.0);
        assertThat(eval("close > 10", s).doubleValue()).isCloseTo(1.0, within(0.01));
    }

    @Test
    void comparisonGt_false() {
        BarSeries s = series(10.0, 10.0, 5.0);
        assertThat(eval("close > 10", s).doubleValue()).isCloseTo(0.0, within(0.01));
    }

    // ---- logical ----

    @Test
    void andOperator() {
        BarSeries s = series(10.0, 12.0, 15.0);
        // close > ref(close,1) = 15 > 12 = true, AND ref(close,1) > ref(close,2) = 12 > 10 = true
        assertThat(eval("close > ref(close, 1) AND ref(close, 1) > ref(close, 2)", s)
                .doubleValue()).isCloseTo(1.0, within(0.01));
    }

    // ---- if ----

    @Test
    void conditional() {
        BarSeries s = series(10.0, 10.0, 15.0);
        assertThat(eval("if(close > 12, close, 0)", s).doubleValue()).isCloseTo(15.0, within(0.01));
    }

    // ---- cross ----

    @Test
    void crossAbove_true() {
        // 构建均线交叉场景：short MA 从下方穿越 long MA
        // 用直接的值测试：昨天 short1 <= long1, 今天 short2 > long2
        BarSeries s = series(10.0, 10.0, 11.0);
        EvalContext ctx = new EvalContext(s, 2);
        ExprNode node = new ExprParser(ExprLexer.tokenize(
                "cross_above(close, ref(close, 1))")).parse();
        // close[t]=11, ref(close,1)=10: 10 <= 10 AND 11 > 10 → true
        assertThat(node.evaluate(ctx).doubleValue()).isCloseTo(1.0, within(0.01));
    }

    // ---- ExpressionFactorComputer integration ----

    @Test
    void computer_computesCorrectly() {
        BarSeries s = series(100.0, 101.0, 102.0, 103.0, 105.0);
        // consecutive_up(3): 102>101 and 103>102 and 105>103 → true = 1.0
        ExpressionFactorComputer c = computer("consecutive_up(3)");
        FactorOutcome outcome = c.computeOutcome(Instant.now(), s, Map.of());
        assertThat(outcome.isNull()).isFalse();
        assertThat(outcome.value().doubleValue()).isCloseTo(1.0, within(0.01));
    }

    @Test
    void computer_divByZero_returnsNull() {
        BarSeries s = series(10.0, 10.0, 10.0, 10.0, 10.0);
        // std requires variance > 0; roc with 0 previous value gives 0
        ExpressionFactorComputer c = computer("roc(close, 1)");
        // roc = (10-10)/10 = 0, not a div by zero. Let's use ln(0)
        c = computer("ln(close - close)");
        // close - close = 0, ln(0) → ArithmeticException → DIVIDE_BY_ZERO
        FactorOutcome outcome = c.computeOutcome(Instant.now(), s, Map.of());
        assertThat(outcome.isNull()).isTrue();
    }
}
