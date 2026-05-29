package com.quantumtrade.market.domain;

/**
 * K 线周期。值与 contracts/avro/MarketBarV1.avsc 的 BarInterval 对齐。
 */
public enum IntervalUnit {
    TICK("tick"),
    M1("1m"),
    M5("5m"),
    M15("15m"),
    M30("30m"),
    M60("60m"),
    DAILY("1d");

    private final String code;

    IntervalUnit(String code) {
        this.code = code;
    }

    /** 用于落 ClickHouse 的 interval_unit 列。 */
    public String code() {
        return code;
    }
}
