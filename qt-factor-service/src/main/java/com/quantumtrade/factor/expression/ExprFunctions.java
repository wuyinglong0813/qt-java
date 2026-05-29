package com.quantumtrade.factor.expression;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;

final class ExprFunctions {

    private static final MathContext MC = new MathContext(10, RoundingMode.HALF_UP);
    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    private ExprFunctions() {}

    static BigDecimal evaluate(String name, List<ExprNode> args, EvalContext ctx) {
        return switch (name.toLowerCase()) {
            case "ref"              -> evaluateRef(args, ctx);
            case "ma"               -> evaluateMa(args, ctx);
            case "sum"              -> evaluateSum(args, ctx);
            case "std"              -> evaluateStd(args, ctx);
            case "max"              -> evaluateMax(args, ctx);
            case "min"              -> evaluateMin(args, ctx);
            case "ln"               -> evaluateLn(args, ctx);
            case "abs"              -> evaluateAbs(args, ctx);
            case "roc"              -> evaluateRoc(args, ctx);
            case "delta"            -> evaluateDelta(args, ctx);
            case "consecutive_up"   -> evaluateConsecutiveUp(args, ctx);
            case "consecutive_down" -> evaluateConsecutiveDown(args, ctx);
            case "cross_above"      -> evaluateCrossAbove(args, ctx);
            case "cross_below"      -> evaluateCrossBelow(args, ctx);
            case "if"               -> evaluateIf(args, ctx);
            default -> throw new IllegalArgumentException("unknown function: " + name);
        };
    }

    static int minRequiredBars(String name, List<ExprNode> args) {
        return switch (name.toLowerCase()) {
            case "ref" -> requireIntArg(args, 1, name) + args.get(0).minRequiredBars();
            case "ma", "sum", "std", "max", "min" -> requireIntArg(args, 1, name);
            case "ln", "abs" -> args.get(0).minRequiredBars();
            case "roc", "delta" -> {
                int n = requireIntArg(args, 1, name);
                yield n + 1;
            }
            case "consecutive_up", "consecutive_down" -> {
                int n = requireIntArg(args, 0, name);
                yield n + 1;
            }
            case "cross_above", "cross_below" ->
                Math.max(args.get(0).minRequiredBars(), args.get(1).minRequiredBars()) + 1;
            case "if" -> Math.max(args.get(0).minRequiredBars(),
                    Math.max(args.get(1).minRequiredBars(), args.get(2).minRequiredBars()));
            default -> 1;
        };
    }

    // ---- implementations ----

    private static BigDecimal evaluateRef(List<ExprNode> args, EvalContext ctx) {
        requireArgCount(args, 2, "ref");
        int n = requireIntArg(args, 1, "ref");
        if (n <= 0) throw new ArithmeticException("ref n must be > 0, got " + n);
        return args.get(0).evaluate(ctx.shift(-n));
    }

    private static BigDecimal evaluateMa(List<ExprNode> args, EvalContext ctx) {
        requireArgCount(args, 2, "ma");
        int n = requireIntArg(args, 1, "ma");
        if (n < 1) throw new ArithmeticException("ma window must be >= 1, got " + n);
        BigDecimal sum = ZERO;
        for (int i = 0; i < n; i++) {
            sum = sum.add(args.get(0).evaluate(ctx.shift(-i)));
        }
        return sum.divide(BigDecimal.valueOf(n), MC);
    }

    private static BigDecimal evaluateSum(List<ExprNode> args, EvalContext ctx) {
        requireArgCount(args, 2, "sum");
        int n = requireIntArg(args, 1, "sum");
        if (n < 1) throw new ArithmeticException("sum window must be >= 1, got " + n);
        BigDecimal sum = ZERO;
        for (int i = 0; i < n; i++) {
            sum = sum.add(args.get(0).evaluate(ctx.shift(-i)));
        }
        return sum;
    }

    private static BigDecimal evaluateStd(List<ExprNode> args, EvalContext ctx) {
        requireArgCount(args, 2, "std");
        int n = requireIntArg(args, 1, "std");
        if (n < 2) throw new ArithmeticException("std window must be >= 2, got " + n);
        BigDecimal[] vals = new BigDecimal[n];
        BigDecimal sum = ZERO;
        for (int i = 0; i < n; i++) {
            vals[i] = args.get(0).evaluate(ctx.shift(-i));
            sum = sum.add(vals[i]);
        }
        BigDecimal mean = sum.divide(BigDecimal.valueOf(n), MC);
        BigDecimal sumSq = ZERO;
        for (BigDecimal v : vals) {
            BigDecimal diff = v.subtract(mean);
            sumSq = sumSq.add(diff.multiply(diff));
        }
        double variance = sumSq.divide(BigDecimal.valueOf(n), MC).doubleValue();
        return BigDecimal.valueOf(Math.sqrt(variance));
    }

    private static BigDecimal evaluateMax(List<ExprNode> args, EvalContext ctx) {
        requireArgCount(args, 2, "max");
        int n = requireIntArg(args, 1, "max");
        if (n < 1) throw new ArithmeticException("max window must be >= 1, got " + n);
        BigDecimal max = args.get(0).evaluate(ctx.shift(0));
        for (int i = 1; i < n; i++) {
            BigDecimal v = args.get(0).evaluate(ctx.shift(-i));
            if (v.compareTo(max) > 0) max = v;
        }
        return max;
    }

    private static BigDecimal evaluateMin(List<ExprNode> args, EvalContext ctx) {
        requireArgCount(args, 2, "min");
        int n = requireIntArg(args, 1, "min");
        if (n < 1) throw new ArithmeticException("min window must be >= 1, got " + n);
        BigDecimal min = args.get(0).evaluate(ctx.shift(0));
        for (int i = 1; i < n; i++) {
            BigDecimal v = args.get(0).evaluate(ctx.shift(-i));
            if (v.compareTo(min) < 0) min = v;
        }
        return min;
    }

    private static BigDecimal evaluateLn(List<ExprNode> args, EvalContext ctx) {
        requireArgCount(args, 1, "ln");
        double v = args.get(0).evaluate(ctx).doubleValue();
        if (v <= 0) throw new ArithmeticException("ln of non-positive: " + v);
        return BigDecimal.valueOf(Math.log(v));
    }

    private static BigDecimal evaluateAbs(List<ExprNode> args, EvalContext ctx) {
        requireArgCount(args, 1, "abs");
        return args.get(0).evaluate(ctx).abs();
    }

    private static BigDecimal evaluateRoc(List<ExprNode> args, EvalContext ctx) {
        requireArgCount(args, 2, "roc");
        int n = requireIntArg(args, 1, "roc");
        if (n <= 0) throw new ArithmeticException("roc n must be > 0, got " + n);
        BigDecimal curr = args.get(0).evaluate(ctx);
        BigDecimal prev = args.get(0).evaluate(ctx.shift(-n));
        if (prev.signum() == 0) throw new ArithmeticException("roc division by zero");
        return curr.subtract(prev).divide(prev, MC);
    }

    private static BigDecimal evaluateDelta(List<ExprNode> args, EvalContext ctx) {
        requireArgCount(args, 2, "delta");
        int n = requireIntArg(args, 1, "delta");
        if (n <= 0) throw new ArithmeticException("delta n must be > 0, got " + n);
        BigDecimal curr = args.get(0).evaluate(ctx);
        BigDecimal prev = args.get(0).evaluate(ctx.shift(-n));
        return curr.subtract(prev);
    }

    private static BigDecimal evaluateConsecutiveUp(List<ExprNode> args, EvalContext ctx) {
        requireArgCount(args, 1, "consecutive_up");
        int n = requireIntArg(args, 0, "consecutive_up");
        if (n <= 0) throw new ArithmeticException("consecutive_up n must be > 0, got " + n);
        for (int i = 0; i < n; i++) {
            EvalContext c1 = ctx.shift(-i);
            EvalContext c2 = ctx.shift(-(i + 1));
            if (c1.fieldValue("close").compareTo(c2.fieldValue("close")) <= 0) {
                return ZERO;
            }
        }
        return ONE;
    }

    private static BigDecimal evaluateConsecutiveDown(List<ExprNode> args, EvalContext ctx) {
        requireArgCount(args, 1, "consecutive_down");
        int n = requireIntArg(args, 0, "consecutive_down");
        if (n <= 0) throw new ArithmeticException("consecutive_down n must be > 0, got " + n);
        for (int i = 0; i < n; i++) {
            EvalContext c1 = ctx.shift(-i);
            EvalContext c2 = ctx.shift(-(i + 1));
            if (c1.fieldValue("close").compareTo(c2.fieldValue("close")) >= 0) {
                return ZERO;
            }
        }
        return ONE;
    }

    private static BigDecimal evaluateCrossAbove(List<ExprNode> args, EvalContext ctx) {
        requireArgCount(args, 2, "cross_above");
        BigDecimal prev1 = args.get(0).evaluate(ctx.shift(-1));
        BigDecimal prev2 = args.get(1).evaluate(ctx.shift(-1));
        BigDecimal curr1 = args.get(0).evaluate(ctx);
        BigDecimal curr2 = args.get(1).evaluate(ctx);
        boolean crossed = prev1.compareTo(prev2) <= 0 && curr1.compareTo(curr2) > 0;
        return crossed ? ONE : ZERO;
    }

    private static BigDecimal evaluateCrossBelow(List<ExprNode> args, EvalContext ctx) {
        requireArgCount(args, 2, "cross_below");
        BigDecimal prev1 = args.get(0).evaluate(ctx.shift(-1));
        BigDecimal prev2 = args.get(1).evaluate(ctx.shift(-1));
        BigDecimal curr1 = args.get(0).evaluate(ctx);
        BigDecimal curr2 = args.get(1).evaluate(ctx);
        boolean crossed = prev1.compareTo(prev2) >= 0 && curr1.compareTo(curr2) < 0;
        return crossed ? ONE : ZERO;
    }

    private static BigDecimal evaluateIf(List<ExprNode> args, EvalContext ctx) {
        requireArgCount(args, 3, "if");
        BigDecimal cond = args.get(0).evaluate(ctx);
        return cond.signum() != 0 ? args.get(1).evaluate(ctx) : args.get(2).evaluate(ctx);
    }

    // ---- helpers ----

    private static void requireArgCount(List<ExprNode> args, int expected, String funcName) {
        if (args.size() != expected) {
            throw new IllegalArgumentException(
                    funcName + " expects " + expected + " arg(s), got " + args.size());
        }
    }

    private static int requireIntArg(List<ExprNode> args, int idx, String funcName) {
        ExprNode node = args.get(idx);
        if (!(node instanceof ExprNode.NumberLiteral lit)) {
            throw new IllegalArgumentException(
                    funcName + " arg " + (idx + 1) + " must be a number literal, got " + node);
        }
        return lit.value().intValue();
    }
}
