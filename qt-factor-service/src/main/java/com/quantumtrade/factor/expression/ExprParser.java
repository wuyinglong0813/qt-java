package com.quantumtrade.factor.expression;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

import static com.quantumtrade.factor.expression.TokenType.*;

public final class ExprParser {

    private final List<Token> tokens;
    private int pos;

    public ExprParser(List<Token> tokens) {
        this.tokens = tokens;
        this.pos = 0;
    }

    public ExprNode parse() {
        ExprNode node = parseExpression();
        if (peek().type() != EOF) {
            Token t = peek();
            throw error("unexpected token after expression: " + t.lexeme(), t.position());
        }
        return node;
    }

    // expression = logicalOr
    private ExprNode parseExpression() {
        return parseLogicalOr();
    }

    // logicalOr = logicalAnd (OR logicalAnd)*
    private ExprNode parseLogicalOr() {
        ExprNode left = parseLogicalAnd();
        while (peek().type() == OR) {
            Token op = advance();
            ExprNode right = parseLogicalAnd();
            left = new ExprNode.BinaryOp(op.type(), left, right);
        }
        return left;
    }

    // logicalAnd = comparison (AND comparison)*
    private ExprNode parseLogicalAnd() {
        ExprNode left = parseComparison();
        while (peek().type() == AND) {
            Token op = advance();
            ExprNode right = parseComparison();
            left = new ExprNode.BinaryOp(op.type(), left, right);
        }
        return left;
    }

    // comparison = addition ((GT|GTE|LT|LTE|EQ|NEQ) addition)?
    private ExprNode parseComparison() {
        ExprNode left = parseAddition();
        TokenType op = peek().type();
        if (op == GT || op == GTE || op == LT || op == LTE || op == EQ || op == NEQ) {
            advance();
            ExprNode right = parseAddition();
            return new ExprNode.BinaryOp(op, left, right);
        }
        return left;
    }

    // addition = term ((PLUS|MINUS) term)*
    private ExprNode parseAddition() {
        ExprNode left = parseTerm();
        while (true) {
            TokenType op = peek().type();
            if (op != PLUS && op != MINUS) break;
            advance();
            ExprNode right = parseTerm();
            left = new ExprNode.BinaryOp(op, left, right);
        }
        return left;
    }

    // term = unary ((STAR|SLASH) unary)*
    private ExprNode parseTerm() {
        ExprNode left = parseUnary();
        while (true) {
            TokenType op = peek().type();
            if (op != STAR && op != SLASH) break;
            advance();
            ExprNode right = parseUnary();
            left = new ExprNode.BinaryOp(op, left, right);
        }
        return left;
    }

    // unary = (MINUS|NOT) unary | call
    private ExprNode parseUnary() {
        TokenType op = peek().type();
        if (op == MINUS || op == NOT) {
            advance();
            ExprNode operand = parseUnary();
            return new ExprNode.UnaryOp(op, operand);
        }
        return parseCall();
    }

    // call = primary (LPAREN args RPAREN)?
    private ExprNode parseCall() {
        if (peek().type() == IDENTIFIER && lookAhead(1) != null && lookAhead(1).type() == LPAREN) {
            String name = advance().lexeme();
            advance(); // skip LPAREN
            List<ExprNode> args = parseArgs();
            expect(RPAREN);
            advance();
            return new ExprNode.FunctionCall(name, args);
        }
        return parsePrimary();
    }

    private List<ExprNode> parseArgs() {
        List<ExprNode> args = new ArrayList<>();
        if (peek().type() == RPAREN) {
            return args; // no args
        }
        args.add(parseExpression());
        while (peek().type() == COMMA) {
            advance();
            args.add(parseExpression());
        }
        return args;
    }

    // primary = NUMBER | STRING | IDENTIFIER | LPAREN expression RPAREN
    private ExprNode parsePrimary() {
        Token t = peek();
        return switch (t.type()) {
            case NUMBER -> {
                advance();
                yield new ExprNode.NumberLiteral(t.lexeme());
            }
            case STRING -> {
                advance();
                yield new ExprNode.StringLiteral(t.lexeme());
            }
            case IDENTIFIER -> {
                advance();
                yield new ExprNode.FieldRef(t.lexeme());
            }
            case LPAREN -> {
                advance();
                ExprNode inner = parseExpression();
                expect(RPAREN);
                advance();
                yield inner;
            }
            default -> throw error("unexpected token: " + t.lexeme(), t.position());
        };
    }

    private Token peek() {
        return tokens.get(pos);
    }

    private Token lookAhead(int n) {
        int idx = pos + n;
        return idx < tokens.size() ? tokens.get(idx) : null;
    }

    private Token advance() {
        return tokens.get(pos++);
    }

    private void expect(TokenType expected) {
        if (peek().type() != expected) {
            throw error("expected " + expected + " but got " + peek().lexeme(), peek().position());
        }
    }

    private ExprParseException error(String message, int position) {
        return new ExprParseException(message, position);
    }
}
