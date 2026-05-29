package com.quantumtrade.market.domain;

import java.util.Objects;

/**
 * 股票引用（6 位代码 + 交易所）。
 *
 * <p>不可变 record。
 */
public record SymbolRef(String symbol, Market market) {
    public SymbolRef {
        Objects.requireNonNull(symbol, "symbol");
        Objects.requireNonNull(market, "market");
        if (symbol.length() != 6) {
            throw new IllegalArgumentException("symbol must be 6 digits, got " + symbol);
        }
    }
}
