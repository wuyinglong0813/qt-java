package com.quantumtrade.factor.expression;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class ExprLexerTest {

    @Test
    void emptyInput_throws() {
        assertThatThrownBy(() -> ExprLexer.tokenize(""))
                .isInstanceOf(ExprParseException.class)
                .hasMessageContaining("empty");
    }

    @Test
    void blankInput_throws() {
        assertThatThrownBy(() -> ExprLexer.tokenize("   "))
                .isInstanceOf(ExprParseException.class)
                .hasMessageContaining("empty");
    }

    @Test
    void nullInput_throws() {
        assertThatThrownBy(() -> ExprLexer.tokenize(null))
                .isInstanceOf(ExprParseException.class);
    }

    @Test
    void simpleNumber() {
        List<Token> tokens = ExprLexer.tokenize("42");
        assertThat(tokens).hasSize(2); // NUMBER + EOF
        assertThat(tokens.get(0).type()).isEqualTo(TokenType.NUMBER);
        assertThat(tokens.get(0).lexeme()).isEqualTo("42");
    }

    @Test
    void decimalNumber() {
        List<Token> tokens = ExprLexer.tokenize("12.34");
        assertThat(tokens.get(0).type()).isEqualTo(TokenType.NUMBER);
        assertThat(tokens.get(0).lexeme()).isEqualTo("12.34");
    }

    @Test
    void arithmeticExpression() {
        List<Token> tokens = ExprLexer.tokenize("1 + 2 * 3");
        assertThat(tokens).extracting(Token::type).containsExactly(
                TokenType.NUMBER, TokenType.PLUS, TokenType.NUMBER,
                TokenType.STAR, TokenType.NUMBER, TokenType.EOF);
    }

    @Test
    void functionCall() {
        List<Token> tokens = ExprLexer.tokenize("ma(close, 5)");
        assertThat(tokens).extracting(Token::type).containsExactly(
                TokenType.IDENTIFIER, TokenType.LPAREN, TokenType.IDENTIFIER,
                TokenType.COMMA, TokenType.NUMBER, TokenType.RPAREN, TokenType.EOF);
    }

    @Test
    void multiCharOperators() {
        List<Token> tokens = ExprLexer.tokenize(">= <= == !=");
        assertThat(tokens).extracting(Token::type).containsExactly(
                TokenType.GTE, TokenType.LTE, TokenType.EQ, TokenType.NEQ, TokenType.EOF);
    }

    @Test
    void keywords() {
        List<Token> tokens = ExprLexer.tokenize("AND OR NOT");
        assertThat(tokens).extracting(Token::type).containsExactly(
                TokenType.AND, TokenType.OR, TokenType.NOT, TokenType.EOF);
    }

    @Test
    void keywords_caseInsensitive() {
        List<Token> tokens = ExprLexer.tokenize("and or not");
        assertThat(tokens).extracting(Token::type).containsExactly(
                TokenType.AND, TokenType.OR, TokenType.NOT, TokenType.EOF);
    }

    @Test
    void stringLiteral() {
        List<Token> tokens = ExprLexer.tokenize("'hello'");
        assertThat(tokens.get(0).type()).isEqualTo(TokenType.STRING);
        assertThat(tokens.get(0).lexeme()).isEqualTo("hello");
    }

    @Test
    void lineComment_skipped() {
        List<Token> tokens = ExprLexer.tokenize("// comment\n42");
        assertThat(tokens).hasSize(2);
        assertThat(tokens.get(0).type()).isEqualTo(TokenType.NUMBER);
    }

    @Test
    void invalidChar_throws() {
        assertThatThrownBy(() -> ExprLexer.tokenize("@"))
                .isInstanceOf(ExprParseException.class)
                .hasMessageContaining("unexpected character");
    }

    @Test
    void consecutiveUp() {
        List<Token> tokens = ExprLexer.tokenize("consecutive_up(3)");
        assertThat(tokens).extracting(Token::type).containsExactly(
                TokenType.IDENTIFIER, TokenType.LPAREN,
                TokenType.NUMBER, TokenType.RPAREN, TokenType.EOF);
    }
}
