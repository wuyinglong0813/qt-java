package com.quantumtrade.factor.domain;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

/**
 * 单只标的的 K 线序列，按交易日**升序**排列（旧 → 新）。
 *
 * <p>不可变；构造时拷贝传入列表并校验：
 * <ul>
 *   <li>所有 bar.symbol 一致</li>
 *   <li>tradeDate 单调递增（不允许重复，不允许乱序）</li>
 *   <li>过滤掉 suspended=true 的 bar（停牌日因子计算应跳过，由调用方决策；本类**不**自动跳过）</li>
 * </ul>
 *
 * <p>窗口取值约定：
 * <ul>
 *   <li>{@link #lastN(int)} 返回最后 N 根（最新的在末尾）。</li>
 *   <li>窗口不足时返回少于 N 根，由 FactorComputer 自己判断 INSUFFICIENT_BARS。</li>
 * </ul>
 */
public final class BarSeries {

    private final String symbol;
    private final List<HistoricalBar> bars;

    public BarSeries(String symbol, List<HistoricalBar> ascByDate) {
        this.symbol = Objects.requireNonNull(symbol);
        Objects.requireNonNull(ascByDate);
        List<HistoricalBar> copy = new ArrayList<>(ascByDate.size());
        LocalDate prev = null;
        for (HistoricalBar b : ascByDate) {
            if (!symbol.equals(b.symbol())) {
                throw new IllegalArgumentException(
                        "bar.symbol=" + b.symbol() + " != series.symbol=" + symbol);
            }
            if (prev != null && !b.tradeDate().isAfter(prev)) {
                throw new IllegalArgumentException(
                        "bar 序列非严格升序: prev=" + prev + " curr=" + b.tradeDate());
            }
            prev = b.tradeDate();
            copy.add(b);
        }
        this.bars = Collections.unmodifiableList(copy);
    }

    public String symbol() { return symbol; }

    public List<HistoricalBar> bars() { return bars; }

    public int size() { return bars.size(); }

    public boolean isEmpty() { return bars.isEmpty(); }

    /** 最新 bar（末尾），空序列抛异常。 */
    public HistoricalBar last() {
        if (bars.isEmpty()) {
            throw new IllegalStateException("empty bar series: " + symbol);
        }
        return bars.get(bars.size() - 1);
    }

    /**
     * 取末尾 N 根；不足时返回全部。
     *
     * @return 升序子列表（不含 suspended 过滤；由 FactorComputer 自己处理）
     */
    public List<HistoricalBar> lastN(int n) {
        if (n <= 0) {
            throw new IllegalArgumentException("n must be > 0, got " + n);
        }
        int from = Math.max(0, bars.size() - n);
        return bars.subList(from, bars.size());
    }
}
