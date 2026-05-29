package com.quantumtrade.factor.expression;

public record Token(TokenType type, String lexeme, int position) {

    @Override
    public String toString() {
        return type + (lexeme.isEmpty() ? "" : "(" + lexeme + ")");
    }
}
