package com.quantumtrade.factor.expression;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class ExprLexer {

    private static final Map<String, TokenType> KEYWORDS = Map.of(
            "AND", TokenType.AND,
            "OR", TokenType.OR,
            "NOT", TokenType.NOT
    );

    private static final Set<Character> OPERATOR_CHARS = Set.of(
            '+', '-', '*', '/', '>', '<', '=', '!', '(', ')', ','
    );

    private final String input;
    private int pos;

    private ExprLexer(String input) {
        this.input = input;
        this.pos = 0;
    }

    public static List<Token> tokenize(String input) {
        if (input == null || input.isBlank()) {
            throw new ExprParseException("empty expression");
        }
        return new ExprLexer(input).tokenize();
    }

    private List<Token> tokenize() {
        List<Token> tokens = new ArrayList<>();
        while (pos < input.length()) {
            char c = input.charAt(pos);

            if (Character.isWhitespace(c)) {
                pos++;
                continue;
            }

            // skip line comments
            if (c == '/' && pos + 1 < input.length() && input.charAt(pos + 1) == '/') {
                skipLineComment();
                continue;
            }

            if (c == '\'' || c == '"') {
                tokens.add(readString(c));
                continue;
            }

            if (Character.isDigit(c)) {
                tokens.add(readNumber());
                continue;
            }

            if (Character.isLetter(c) || c == '_') {
                tokens.add(readIdentifierOrKeyword());
                continue;
            }

            if (OPERATOR_CHARS.contains(c)) {
                tokens.add(readOperator());
                continue;
            }

            throw new ExprParseException("unexpected character: '" + c + "'", pos);
        }
        tokens.add(new Token(TokenType.EOF, "", pos));
        return tokens;
    }

    private void skipLineComment() {
        pos += 2;
        while (pos < input.length() && input.charAt(pos) != '\n') {
            pos++;
        }
    }

    private Token readString(char quote) {
        int start = pos;
        pos++; // skip opening quote
        StringBuilder sb = new StringBuilder();
        while (pos < input.length()) {
            char c = input.charAt(pos);
            if (c == quote) {
                pos++; // skip closing quote
                return new Token(TokenType.STRING, sb.toString(), start);
            }
            if (c == '\\' && pos + 1 < input.length()) {
                pos++;
                sb.append(input.charAt(pos));
            } else {
                sb.append(c);
            }
            pos++;
        }
        throw new ExprParseException("unclosed string literal", start);
    }

    private Token readNumber() {
        int start = pos;
        StringBuilder sb = new StringBuilder();
        boolean hasDot = false;
        while (pos < input.length()) {
            char c = input.charAt(pos);
            if (Character.isDigit(c)) {
                sb.append(c);
                pos++;
            } else if (c == '.' && !hasDot) {
                hasDot = true;
                sb.append(c);
                pos++;
            } else {
                break;
            }
        }
        return new Token(TokenType.NUMBER, sb.toString(), start);
    }

    private Token readIdentifierOrKeyword() {
        int start = pos;
        StringBuilder sb = new StringBuilder();
        while (pos < input.length()) {
            char c = input.charAt(pos);
            if (Character.isLetterOrDigit(c) || c == '_') {
                sb.append(c);
                pos++;
            } else {
                break;
            }
        }
        String lexeme = sb.toString();
        TokenType type = KEYWORDS.getOrDefault(lexeme.toUpperCase(), TokenType.IDENTIFIER);
        return new Token(type, lexeme, start);
    }

    private Token readOperator() {
        int start = pos;
        char c = input.charAt(pos);
        pos++;

        if (pos < input.length()) {
            char next = input.charAt(pos);
            String twoChar = "" + c + next;
            TokenType twoCharType = switch (twoChar) {
                case ">=" -> TokenType.GTE;
                case "<=" -> TokenType.LTE;
                case "==" -> TokenType.EQ;
                case "!=" -> TokenType.NEQ;
                default -> null;
            };
            if (twoCharType != null) {
                pos++;
                return new Token(twoCharType, twoChar, start);
            }
        }

        TokenType singleType = switch (c) {
            case '+' -> TokenType.PLUS;
            case '-' -> TokenType.MINUS;
            case '*' -> TokenType.STAR;
            case '/' -> TokenType.SLASH;
            case '>' -> TokenType.GT;
            case '<' -> TokenType.LT;
            case '!' -> throw new ExprParseException("unexpected '!', did you mean NOT or != ?", start);
            case '(' -> TokenType.LPAREN;
            case ')' -> TokenType.RPAREN;
            case ',' -> TokenType.COMMA;
            default -> throw new ExprParseException("unexpected character: '" + c + "'", start);
        };
        return new Token(singleType, String.valueOf(c), start);
    }
}
