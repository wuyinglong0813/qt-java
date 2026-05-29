package com.quantumtrade.factor.domain;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * factor-service 内部 K 线 DTO（与 market-data 的 MarketBar 解耦）。
 *
 * <p>来源：ClickHouse {@code qt.market_bar FINAL}。
 *
 * <p>设计：
 * <ul>
 *   <li>不直接复用 {@code com.quantumtrade.market.domain.MarketBar}，避免跨服务领域耦合。</li>
 *   <li>所有价格字段 BigDecimal，scale=4（与 ClickHouse 表 Decimal(20,4) 对齐）。</li>
 *   <li>停牌日的 bar 由调用方过滤；本对象不携带"停牌但价格补零"语义。</li>
 * </ul>
 *
 * <p>注意：表内不存 {@code pre_close}（前收）。如因子需要"昨日收盘"，请用 series 中前一根 bar 的 close。
 *
 * @param symbol     6 位代码
 * @param tradeDate  交易日（按收盘时间所在自然日，Asia/Shanghai）
 * @param open       开盘
 * @param high       最高
 * @param low        最低
 * @param close      收盘
 * @param volume     成交量（股）
 * @param amount     成交额（元）
 * @param suspended  是否停牌
 */
public record HistoricalBar(
        String symbol,
        LocalDate tradeDate,
        BigDecimal open,
        BigDecimal high,
        BigDecimal low,
        BigDecimal close,
        long volume,
        BigDecimal amount,
        boolean suspended
) {
}
