package com.quantumtrade.factor.expression;

import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;
import java.util.List;

public sealed abstract class ExprNode {

    private static final MathContext MC = new MathContext(10, RoundingMode.HALF_UP);
    private static final BigDecimal ONE = BigDecimal.ONE;
    private static final BigDecimal ZERO = BigDecimal.ZERO;

    public abstract BigDecimal evaluate(EvalContext ctx);

    public abstract int minRequiredBars();

    // ---- leaf nodes ----

    public static final class NumberLiteral extends ExprNode {
        private final BigDecimal value;

        public NumberLiteral(BigDecimal value) {
            this.value = value;
        }

        public NumberLiteral(String text) {
            this.value = new BigDecimal(text);
        }

        public BigDecimal value() {
            return value;
        }

        @Override
        public BigDecimal evaluate(EvalContext ctx) {
            return value;
        }

        @Override
        public int minRequiredBars() {
            return 1;
        }

        @Override
        public String toString() {
            return value.toPlainString();
        }
    }

    public static final class StringLiteral extends ExprNode {
        private final String value;

        public StringLiteral(String value) {
            this.value = value;
        }

        public String value() {
            return value;
        }

        @Override
        public BigDecimal evaluate(EvalContext ctx) {
            return ctx.fieldValue(value);
        }

        @Override
        public int minRequiredBars() {
            return 1;
        }

        @Override
        public String toString() {
            return "'" + value + "'";
        }
    }

    public static final class FieldRef extends ExprNode {
        private final String field;

        public FieldRef(String field) {
            this.field = field;
        }

        public String field() {
            return field;
        }

        @Override
        public BigDecimal evaluate(EvalContext ctx) {
            return ctx.fieldValue(field);
        }

        @Override
        public int minRequiredBars() {
            return 1;
        }

        @Override
        public String toString() {
            return field;
        }
    }

    // ---- unary ----

    public static final class UnaryOp extends ExprNode {
        private final TokenType op;
        private final ExprNode operand;

        public UnaryOp(TokenType op, ExprNode operand) {
            this.op = op;
            this.operand = operand;
        }

        public TokenType op() {
            return op;
        }

        public ExprNode operand() {
            return operand;
        }

        @Override
        public BigDecimal evaluate(EvalContext ctx) {
            BigDecimal v = operand.evaluate(ctx);
            return switch (op) {
                case MINUS -> v.negate();
                case NOT -> v.signum() != 0 ? ZERO : ONE;
                default -> throw new IllegalStateException("unknown unary op: " + op);
            };
        }

        @Override
        public int minRequiredBars() {
            return operand.minRequiredBars();
        }

        @Override
        public String toString() {
            return op + "(" + operand + ")";
        }
    }

    // ---- binary ----

    public static final class BinaryOp extends ExprNode {
        private final TokenType op;
        private final ExprNode left;
        private final ExprNode right;

        public BinaryOp(TokenType op, ExprNode left, ExprNode right) {
            this.op = op;
            this.left = left;
            this.right = right;
        }

        public TokenType op() {
            return op;
        }

        public ExprNode left() {
            return left;
        }

        public ExprNode right() {
            return right;
        }

        @Override
        public BigDecimal evaluate(EvalContext ctx) {
            return switch (op) {
                case AND -> {
                    BigDecimal l = left.evaluate(ctx);
                    BigDecimal r = right.evaluate(ctx);
                    yield (l.signum() != 0 && r.signum() != 0) ? ONE : ZERO;
                }
                case OR -> {
                    BigDecimal l = left.evaluate(ctx);
                    BigDecimal r = right.evaluate(ctx);
                    yield (l.signum() != 0 || r.signum() != 0) ? ONE : ZERO;
                }
                case GT -> left.evaluate(ctx).compareTo(right.evaluate(ctx)) > 0 ? ONE : ZERO;
                case GTE -> left.evaluate(ctx).compareTo(right.evaluate(ctx)) >= 0 ? ONE : ZERO;
                case LT -> left.evaluate(ctx).compareTo(right.evaluate(ctx)) < 0 ? ONE : ZERO;
                case LTE -> left.evaluate(ctx).compareTo(right.evaluate(ctx)) <= 0 ? ONE : ZERO;
                case EQ -> left.evaluate(ctx).compareTo(right.evaluate(ctx)) == 0 ? ONE : ZERO;
                case NEQ -> left.evaluate(ctx).compareTo(right.evaluate(ctx)) != 0 ? ONE : ZERO;
                case PLUS -> left.evaluate(ctx).add(right.evaluate(ctx), MC);
                case MINUS -> left.evaluate(ctx).subtract(right.evaluate(ctx), MC);
                case STAR -> left.evaluate(ctx).multiply(right.evaluate(ctx), MC);
                case SLASH -> left.evaluate(ctx).divide(right.evaluate(ctx), MC);
                default -> throw new IllegalStateException("unknown binary op: " + op);
            };
        }

        @Override
        public int minRequiredBars() {
            return Math.max(left.minRequiredBars(), right.minRequiredBars());
        }

        @Override
        public String toString() {
            return "(" + left + " " + op + " " + right + ")";
        }
    }

    // ---- function call ----

    public static final class FunctionCall extends ExprNode {
        private final String function;
        private final List<ExprNode> args;

        public FunctionCall(String function, List<ExprNode> args) {
            this.function = function;
            this.args = List.copyOf(args);
        }

        public String function() {
            return function;
        }

        public List<ExprNode> args() {
            return args;
        }

        @Override
        public BigDecimal evaluate(EvalContext ctx) {
            return ExprFunctions.evaluate(function, args, ctx);
        }

        @Override
        public int minRequiredBars() {
            return ExprFunctions.minRequiredBars(function, args);
        }

        @Override
        public String toString() {
            StringBuilder sb = new StringBuilder(function).append("(");
            for (int i = 0; i < args.size(); i++) {
                if (i > 0) sb.append(", ");
                sb.append(args.get(i));
            }
            return sb.append(")").toString();
        }
    }
}
