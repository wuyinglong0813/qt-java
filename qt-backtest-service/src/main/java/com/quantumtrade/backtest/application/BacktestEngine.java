package com.quantumtrade.backtest.application;

import com.quantumtrade.backtest.adapter.clickhouse.MarketBarLoader;
import com.quantumtrade.backtest.adapter.clickhouse.MarketBarLoader.Bar;
import com.quantumtrade.backtest.config.BacktestProperties;
import com.quantumtrade.backtest.domain.BacktestRun;
import com.quantumtrade.backtest.domain.DailyPosition;
import com.quantumtrade.backtest.domain.EquityPoint;
import com.quantumtrade.backtest.infrastructure.FactorComputeClient;
import com.quantumtrade.backtest.infrastructure.FactorComputeClient.FactorValueRow;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 回测引擎：日频回放历史数据，按因子值排名模拟交易，计算权益曲线和指标。
 *
 * <p>策略（简化版）：
 * <ul>
 *   <li>每个交易日按因子值降序排列所有 symbol</li>
 *   <li>做多 topK 只（因子值最大）</li>
 *   <li>T+1 执行：当日收盘价入场，holdDays 后收盘价出场</li>
 *   <li>等权重分配</li>
 * </ul>
 */
@Service
public class BacktestEngine {

    private static final Logger log = LoggerFactory.getLogger(BacktestEngine.class);
    private static final BigDecimal INITIAL_EQUITY = BigDecimal.valueOf(1_000_000);

    private final MarketBarLoader barLoader;
    private final FactorComputeClient factorClient;
    private final BacktestProperties props;

    public BacktestEngine(MarketBarLoader barLoader,
                           FactorComputeClient factorClient,
                           BacktestProperties props) {
        this.barLoader = barLoader;
        this.factorClient = factorClient;
        this.props = props;
    }

    public record BacktestOutput(
            List<DailyPosition> positions,
            List<EquityPoint> equityCurve,
            MetricsCalculator.Metrics metrics
    ) {}

    /**
     * 执行回测。
     *
     * @param run 回测任务
     * @return 回测输出（持仓明细 + 权益曲线 + 指标）
     */
    public BacktestOutput execute(BacktestRun run) {
        log.info("backtest start: id={} factors={} range=[{}, {}]",
                run.id(), run.factorIds(), run.startDate(), run.endDate());

        // 收集回测区间内所有交易日
        List<LocalDate> tradeDates = collectTradeDates(run.startDate(), run.endDate());
        if (tradeDates.isEmpty()) {
            throw new IllegalStateException("回测区间内无交易日数据");
        }

        // 预先为整个区间计算因子（每个交易日调用一次 factor-service）
        Map<LocalDate, List<FactorValueRow>> factorCache = new LinkedHashMap<>();
        for (LocalDate date : tradeDates) {
            // 先检查是否已落库；未落库则触发计算
            List<FactorValueRow> values = factorClient.queryValues(date);
            if (values.isEmpty()) {
                List<String> symbols = barLoader.listSymbolsOn(date);
                if (!symbols.isEmpty()) {
                    factorClient.triggerCompute(date, symbols, run.factorIds());
                    values = factorClient.queryValues(date);
                }
            }
            factorCache.put(date, values);
        }

        // 按 symbol 分组预加载历史 bar（只需要最后一个日期，用于 PIT 安全参考）
        // 实际上每个交易日都需要加载当日的 bar 来确定收盘价
        Map<LocalDate, Map<String, Bar>> barCache = new HashMap<>();
        for (LocalDate date : tradeDates) {
            List<String> symbols = barLoader.listSymbolsOn(date);
            Map<String, Bar> dayBars = new HashMap<>();
            for (String sym : symbols) {
                List<Bar> bars = barLoader.load(sym, date, 1);
                if (!bars.isEmpty() && bars.get(bars.size() - 1).tradeDate().equals(date)) {
                    dayBars.put(sym, bars.get(bars.size() - 1));
                }
            }
            barCache.put(date, dayBars);
        }

        // 模拟交易
        List<DailyPosition> allPositions = new ArrayList<>();
        List<EquityPoint> equityCurve = new ArrayList<>();
        BigDecimal equity = INITIAL_EQUITY;
        equityCurve.add(new EquityPoint(tradeDates.get(0), equity, BigDecimal.ZERO, BigDecimal.ZERO));

        // 持仓队列：entryDate → list of (symbol, entryPrice, shares)
        Map<LocalDate, List<OpenPosition>> pendingExits = new LinkedHashMap<>();

        for (int di = 0; di < tradeDates.size(); di++) {
            LocalDate date = tradeDates.get(di);
            Map<String, Bar> todayBars = barCache.getOrDefault(date, Map.of());
            List<FactorValueRow> todayFactors = factorCache.getOrDefault(date, List.of());

            // 1. 处理今日到期的持仓（平仓）
            List<OpenPosition> maturing = pendingExits.remove(date);
            if (maturing != null) {
                for (OpenPosition pos : maturing) {
                    Bar exitBar = todayBars.get(pos.symbol);
                    BigDecimal exitPrice = exitBar != null ? exitBar.close() : pos.entryPrice;
                    BigDecimal pnl = exitPrice.subtract(pos.entryPrice).multiply(pos.shares);
                    BigDecimal retPct = pos.entryPrice.signum() != 0
                            ? exitPrice.subtract(pos.entryPrice).divide(pos.entryPrice, RoundingMode.HALF_UP)
                            .setScale(6, RoundingMode.HALF_UP)
                            : BigDecimal.ZERO;
                    equity = equity.add(pnl);
                    allPositions.add(new DailyPosition(date, pos.symbol, pos.factorValue,
                            pos.rank, 1, pos.entryPrice, exitPrice, pnl, retPct));
                }
            }

            // 2. 按因子值排序，选 topK
            if (!todayFactors.isEmpty() && !todayBars.isEmpty()) {
                // factorId → (symbol → value)
                String primaryFactor = run.factorIds().get(0);
                List<FactorValueRow> ranked = todayFactors.stream()
                        .filter(r -> r.factorId().equals(primaryFactor) && r.value() != null)
                        .sorted(Comparator.comparing(FactorValueRow::value).reversed())
                        .toList();

                int k = Math.min(props.getTopK(), ranked.size());
                BigDecimal cashPerPosition = equity.divide(BigDecimal.valueOf(k), 2, RoundingMode.HALF_UP);

                for (int i = 0; i < k; i++) {
                    FactorValueRow fv = ranked.get(i);
                    Bar bar = todayBars.get(fv.symbol());
                    if (bar == null || bar.suspended()) continue;

                    BigDecimal entryPrice = bar.close();
                    BigDecimal shares = cashPerPosition.divide(entryPrice, 0, RoundingMode.DOWN);
                    if (shares.signum() == 0) continue;

                    LocalDate exitDate = findExitDate(tradeDates, di + props.getExecutionDelayDays()
                            + props.getHoldingPeriodDays());
                    if (exitDate == null) continue;

                    BigDecimal cost = entryPrice.multiply(shares);
                    equity = equity.subtract(cost);

                    pendingExits.computeIfAbsent(exitDate, d -> new ArrayList<>())
                            .add(new OpenPosition(fv.symbol(), entryPrice, shares,
                                    fv.value(), i + 1));
                }
            }

            // 3. 记录权益
            BigDecimal dailyReturn = BigDecimal.ZERO;
            if (equityCurve.size() >= 2) {
                EquityPoint prev = equityCurve.get(equityCurve.size() - 1);
                if (prev.equity().signum() != 0) {
                    dailyReturn = equity.subtract(prev.equity()).divide(prev.equity(), RoundingMode.HALF_UP)
                            .setScale(6, RoundingMode.HALF_UP);
                }
            }
            BigDecimal cumReturn = INITIAL_EQUITY.signum() != 0
                    ? equity.subtract(INITIAL_EQUITY).divide(INITIAL_EQUITY, RoundingMode.HALF_UP)
                    .setScale(6, RoundingMode.HALF_UP)
                    : BigDecimal.ZERO;
            equityCurve.add(new EquityPoint(date, equity, dailyReturn, cumReturn));

            if (di % 20 == 0) {
                log.debug("backtest progress: date={} equity={} positions={}",
                        date, equity.setScale(2, RoundingMode.HALF_UP),
                        pendingExits.values().stream().mapToInt(List::size).sum());
            }
        }

        // 计算指标
        List<Double> factorVals = new ArrayList<>();
        List<Double> fwdReturns = new ArrayList<>();
        for (DailyPosition pos : allPositions) {
            factorVals.add(pos.factorValue().doubleValue());
            fwdReturns.add(pos.returnPct().doubleValue());
        }
        MetricsCalculator.Metrics metrics = MetricsCalculator.calculate(equityCurve, factorVals, fwdReturns);

        log.info("backtest done: id={} days={} positions={} totalReturn={} sharpe={} maxDd={} ic={}",
                run.id(), equityCurve.size(), allPositions.size(),
                metrics.totalReturn(), metrics.sharpeRatio(),
                metrics.maxDrawdown(), metrics.icPearson());

        return new BacktestOutput(allPositions, equityCurve, metrics);
    }

    private List<LocalDate> collectTradeDates(LocalDate start, LocalDate end) {
        List<LocalDate> dates = new ArrayList<>();
        LocalDate d = start;
        while (!d.isAfter(end)) {
            List<String> symbols = barLoader.listSymbolsOn(d);
            if (!symbols.isEmpty()) dates.add(d);
            d = d.plusDays(1);
        }
        return dates;
    }

    private LocalDate findExitDate(List<LocalDate> tradeDates, int targetIndex) {
        if (targetIndex >= tradeDates.size()) return null;
        return tradeDates.get(targetIndex);
    }

    /** 未平仓持仓 */
    private record OpenPosition(String symbol, BigDecimal entryPrice, BigDecimal shares,
                                 BigDecimal factorValue, int rank) {}
}
