package com.quantumtrade.market.domain;

/**
 * 交易所枚举。值与 contracts/avro/MarketBarV1.avsc 的 Market enum 完全对齐。
 *
 * <p>添加新交易所只能 append，不能调整顺序（Avro 兼容性约定）。
 */
public enum Market {
    SH,
    SZ,
    BJ
}
