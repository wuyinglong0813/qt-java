package com.quantumtrade.factor.domain;

import java.time.LocalDate;
import java.util.List;

/**
 * 历史 K 线读取 SPI（PIT 安全的边界）。
 *
 * <p><b>PIT 强制</b>：所有实现必须保证返回的 bar 满足 {@code bar.tradeDate <= asOf}，
 * 严禁出现 {@code > asOf} 的数据；违反将导致因子未来函数泄露，离线 AUC 虚高、实盘崩盘。
 *
 * <p>典型实现：{@code ClickHouseMarketBarLoader}，用 {@code WHERE ts <= ?} 强制约束。
 */
public interface MarketBarLoader {

    /**
     * 加载单只标的的历史 K 线，按交易日升序（旧 → 新）。
     *
     * @param symbol     6 位代码
     * @param asOf       PIT 基准日（含；T 日收盘后包含 T 日数据）
     * @param maxBars    最多返回多少根；至少覆盖目标因子的窗口长度
     * @return 不为 null；可能为空（如新股、停牌全部、PIT 早于上市）
     */
    BarSeries load(String symbol, LocalDate asOf, int maxBars);

    /**
     * 批量加载（性能优化口子）。默认实现为循环单只加载，
     * 高性能实现可改为单条 SQL with IN clause。
     */
    default List<BarSeries> loadBatch(List<String> symbols, LocalDate asOf, int maxBars) {
        return symbols.stream().map(s -> load(s, asOf, maxBars)).toList();
    }

    /**
     * 列出指定交易日有 bar 的全部 symbol。
     *
     * <p>FactorComputeService 当未指定 symbols 时调用此方法发现当日宇宙。
     */
    java.util.List<String> listSymbolsOn(LocalDate tradeDate);
}
