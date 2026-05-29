package com.quantumtrade.factor.impl;

import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.FactorMetadata;
import com.quantumtrade.factor.domain.FactorOutcome;
import com.quantumtrade.factor.expression.EvalContext;
import com.quantumtrade.factor.expression.ExprNode;

import java.math.BigDecimal;
import java.util.Objects;

/**
 * 表达式驱动的因子计算器，无需为每个因子单独编写 Java 类。
 *
 * <p>通过 {@link ExprNode} 在 YAML 的 expression 字段中动态注入计算逻辑。
 * PIT 校验、空序列检查和异常容错由父类 {@link AbstractBarSeriesFactor} 提供。
 */
public final class ExpressionFactorComputer extends AbstractBarSeriesFactor {

    private final ExprNode expression;
    private final int minRequiredBars;

    public ExpressionFactorComputer(FactorMetadata metadata, ExprNode expression) {
        super(metadata);
        this.expression = Objects.requireNonNull(expression, "expression 不能为 null");
        this.minRequiredBars = expression.minRequiredBars();
    }

    @Override
    protected FactorOutcome doCompute(BarSeries series) {
        if (series.size() < minRequiredBars) {
            return FactorOutcome.nullWith(FactorOutcome.NullReason.INSUFFICIENT_BARS);
        }
        try {
            EvalContext ctx = new EvalContext(series, series.size() - 1);
            BigDecimal result = expression.evaluate(ctx);
            return FactorOutcome.of(scaled(result));
        } catch (ArithmeticException e) {
            return FactorOutcome.nullWith(FactorOutcome.NullReason.DIVIDE_BY_ZERO);
        } catch (IndexOutOfBoundsException e) {
            return FactorOutcome.nullWith(FactorOutcome.NullReason.INSUFFICIENT_BARS);
        }
    }
}
