package com.quantumtrade.factor.expression;

import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.HistoricalBar;

import java.math.BigDecimal;

public record EvalContext(BarSeries series, int index) {

    public BigDecimal fieldValue(String field) {
        HistoricalBar bar = series.bars().get(index);
        return switch (field) {
            case "close"  -> bar.close();
            case "open"   -> bar.open();
            case "high"   -> bar.high();
            case "low"    -> bar.low();
            case "volume" -> BigDecimal.valueOf(bar.volume());
            case "amount" -> bar.amount();
            default -> throw new IllegalArgumentException("unknown field: " + field);
        };
    }

    public EvalContext shift(int offset) {
        return new EvalContext(series, index + offset);
    }
}
