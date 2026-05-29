package com.quantumtrade.factor.expression;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class ExprParserTest {

    private ExprNode parse(String input) {
        return new ExprParser(ExprLexer.tokenize(input)).parse();
    }

    @Test
    void numberLiteral() {
        ExprNode node = parse("42.5");
        assertThat(node).isInstanceOf(ExprNode.NumberLiteral.class);
        assertThat(((ExprNode.NumberLiteral) node).value().toPlainString()).isEqualTo("42.5");
    }

    @Test
    void fieldRef() {
        ExprNode node = parse("close");
        assertThat(node).isInstanceOf(ExprNode.FieldRef.class);
        assertThat(((ExprNode.FieldRef) node).field()).isEqualTo("close");
    }

    @Test
    void simpleAddition() {
        ExprNode node = parse("close + 1");
        assertThat(node).isInstanceOf(ExprNode.BinaryOp.class);
        ExprNode.BinaryOp op = (ExprNode.BinaryOp) node;
        assertThat(op.op()).isEqualTo(TokenType.PLUS);
    }

    @Test
    void multiplicationPrecedence() {
        // 1 + 2 * 3 应解析为 1 + (2 * 3)，左侧为加法
        ExprNode node = parse("1 + 2 * 3");
        ExprNode.BinaryOp op = (ExprNode.BinaryOp) node;
        assertThat(op.op()).isEqualTo(TokenType.PLUS);
        assertThat(op.right()).isInstanceOf(ExprNode.BinaryOp.class);
        assertThat(((ExprNode.BinaryOp) op.right()).op()).isEqualTo(TokenType.STAR);
    }

    @Test
    void parensOverridePrecedence() {
        ExprNode node = parse("(1 + 2) * 3");
        ExprNode.BinaryOp op = (ExprNode.BinaryOp) node;
        assertThat(op.op()).isEqualTo(TokenType.STAR);
        assertThat(op.left()).isInstanceOf(ExprNode.BinaryOp.class);
        assertThat(((ExprNode.BinaryOp) op.left()).op()).isEqualTo(TokenType.PLUS);
    }

    @Test
    void functionCall() {
        ExprNode node = parse("ma(close, 5)");
        assertThat(node).isInstanceOf(ExprNode.FunctionCall.class);
        ExprNode.FunctionCall call = (ExprNode.FunctionCall) node;
        assertThat(call.function()).isEqualTo("ma");
        assertThat(call.args()).hasSize(2);
    }

    @Test
    void nestedFunction() {
        ExprNode node = parse("ma(ma(close, 5), 3)");
        ExprNode.FunctionCall outer = (ExprNode.FunctionCall) node;
        assertThat(outer.function()).isEqualTo("ma");
        assertThat(outer.args().get(0)).isInstanceOf(ExprNode.FunctionCall.class);
    }

    @Test
    void logicalExpression() {
        ExprNode node = parse("close > open AND volume > 1000000");
        ExprNode.BinaryOp op = (ExprNode.BinaryOp) node;
        assertThat(op.op()).isEqualTo(TokenType.AND);
    }

    @Test
    void unaryNegative() {
        ExprNode node = parse("-close");
        assertThat(node).isInstanceOf(ExprNode.UnaryOp.class);
        ExprNode.UnaryOp unary = (ExprNode.UnaryOp) node;
        assertThat(unary.op()).isEqualTo(TokenType.MINUS);
    }

    @Test
    void unaryNot() {
        ExprNode node = parse("NOT consecutive_up(3)");
        assertThat(node).isInstanceOf(ExprNode.UnaryOp.class);
        ExprNode.UnaryOp unary = (ExprNode.UnaryOp) node;
        assertThat(unary.op()).isEqualTo(TokenType.NOT);
    }

    @Test
    void conditionalExpression() {
        ExprNode node = parse("if(close > open, 1, 0)");
        ExprNode.FunctionCall call = (ExprNode.FunctionCall) node;
        assertThat(call.function()).isEqualTo("if");
        assertThat(call.args()).hasSize(3);
    }

    @Test
    void consecutiveUp() {
        ExprNode node = parse("consecutive_up(3)");
        ExprNode.FunctionCall call = (ExprNode.FunctionCall) node;
        assertThat(call.function()).isEqualTo("consecutive_up");
    }

    @Test
    void emptyInput_throws() {
        assertThatThrownBy(() -> parse(""))
                .isInstanceOf(ExprParseException.class);
    }

    @Test
    void invalidSyntax_throws() {
        assertThatThrownBy(() -> parse("1 + * 2"))
                .isInstanceOf(ExprParseException.class);
    }

    @Test
    void ratOfChange() {
        ExprNode node = parse("roc(close, 20)");
        ExprNode.FunctionCall call = (ExprNode.FunctionCall) node;
        assertThat(call.function()).isEqualTo("roc");
    }

    @Test
    void comparisonWithRef() {
        ExprNode node = parse("close > ref(close, 1) AND ref(close, 1) > ref(close, 2)");
        ExprNode.BinaryOp op = (ExprNode.BinaryOp) node;
        assertThat(op.op()).isEqualTo(TokenType.AND);
    }
}
