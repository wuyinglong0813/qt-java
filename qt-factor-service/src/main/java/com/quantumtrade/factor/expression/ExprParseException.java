package com.quantumtrade.factor.expression;

public class ExprParseException extends RuntimeException {

    private final int position;

    public ExprParseException(String message) {
        this(message, -1);
    }

    public ExprParseException(String message, int position) {
        super(position >= 0 ? message + " at position " + position : message);
        this.position = position;
    }

    public int position() {
        return position;
    }
}
