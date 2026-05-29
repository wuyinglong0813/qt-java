package com.quantumtrade.market.domain;

import java.time.LocalDate;
import java.util.List;

/**
 * 行情拉取 SPI（adapter 边界）。
 *
 * <p>实现可以是 AKShare（默认）、Tushare、聚宽、Mock 等。业务层只面向接口编程。
 */
public interface MarketBarFetcher {

    /**
     * 拉取沪深 300 成分股代码（带市场后缀）。
     *
     * <p>由 adapter 内部决定缓存/源；调用方不关心。
     *
     * @return 不可变列表，至少 200 条；少于 200 视为数据源异常
     */
    List<SymbolRef> fetchHs300Constituents();

    /**
     * 拉取指定日期的日级 K 线快照。
     *
     * <p>实现需要保证：
     * <ul>
     *   <li>返回的每条 bar 价格为<b>不复权</b>原值</li>
     *   <li>停牌股票仍要返回（{@link MarketBar#suspended()} = true）</li>
     *   <li>不做 PIT 校验；PIT 是业务层职责</li>
     * </ul>
     *
     * @param tradeDate 业务日历下的交易日
     * @return 当日 K 线快照（已识别交易所），可能包含非沪深 300 的股票；过滤交给业务层
     */
    List<MarketBar> fetchDailyBars(LocalDate tradeDate);
}
