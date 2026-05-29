package com.quantumtrade.factor.application;

import com.quantumtrade.factor.adapter.clickhouse.FactorValueRepository;
import com.quantumtrade.factor.adapter.clickhouse.FactorValueRepository.FactorValueRow;
import com.quantumtrade.factor.config.FactorComputeProperties;
import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.FactorComputer;
import com.quantumtrade.factor.domain.FactorMetadata;
import com.quantumtrade.factor.domain.FactorOutcome;
import com.quantumtrade.factor.domain.MarketBarLoader;
import com.quantumtrade.factor.infrastructure.FactorComputerRegistry;
import com.quantumtrade.infra.errors.BizException;
import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.infra.trace.TraceIdHolder;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 因子计算编排服务：拉历史 → 跑因子 → 落库。
 *
 * <p>执行步骤：
 * <ol>
 *   <li>校验 asOf 与可选的 symbols/factors 过滤</li>
 *   <li>对每个 symbol 一次性预读 {@code defaultLookbackBars} 根历史 K 线（覆盖最长窗口）</li>
 *   <li>对每个 (symbol, factor) 调用 FactorComputer.compute</li>
 *   <li>聚合所有结果，批量写入 ClickHouse</li>
 *   <li>汇总统计返回</li>
 * </ol>
 *
 * <p>事务边界：ClickHouse 不支持事务；通过 ReplacingMergeTree 主键 + compute_at 时间戳保证幂等。
 *
 * <p>PIT 安全：MarketBarLoader 内部强制 {@code WHERE ts <= ?}，FactorComputer 基类二次校验。
 */
@Service
public class FactorComputeService {

    private static final Logger log = LoggerFactory.getLogger(FactorComputeService.class);
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final int SAMPLE_NULL_LIMIT = 5;

    private final MarketBarLoader loader;
    private final FactorComputerRegistry computers;
    private final FactorValueRepository repo;
    private final FactorComputeProperties props;
    private final Clock clock;

    public FactorComputeService(MarketBarLoader loader,
                                FactorComputerRegistry computers,
                                FactorValueRepository repo,
                                FactorComputeProperties props,
                                Clock clock) {
        this.loader = Objects.requireNonNull(loader);
        this.computers = Objects.requireNonNull(computers);
        this.repo = Objects.requireNonNull(repo);
        this.props = Objects.requireNonNull(props);
        this.clock = Objects.requireNonNull(clock);
    }

    /**
     * 计算指定 asOf 日的因子矩阵。
     *
     * @param asOf       PIT 基准日（必填）
     * @param symbols    可选过滤；null/空 → 用 catalog 内全部已知 symbol（即 ClickHouse 表内）
     * @param factorIds  可选过滤；null/空 → 全部已注册 FactorComputer
     * @return 统计
     */
    public FactorBatchStats compute(LocalDate asOf, List<String> symbols, List<String> factorIds) {
        Objects.requireNonNull(asOf, "asOf 不能为 null");
        LocalDate today = LocalDate.now(clock.withZone(SHANGHAI));
        if (asOf.isAfter(today)) {
            throw new BizException(ErrorCode.SYS_PARAM_INVALID,
                    "asOf=" + asOf + " 超过今日 " + today + "（PIT 违反）");
        }

        // 1. 选 FactorComputer
        List<FactorComputer<BarSeries>> selected = selectComputers(factorIds);
        if (selected.isEmpty()) {
            throw new BizException(ErrorCode.SYS_PARAM_INVALID,
                    "未选中任何 FactorComputer (factorIds=" + factorIds + ")");
        }

        // 2. 选 symbols：未指定时从 ClickHouse 查 asOf 日有 bar 的全部 symbol（动态宇宙）。
        //    若 asOf 当日无 bar（停盘/数据缺失），返回空列表，调用方应自行重试。
        List<String> effectiveSymbols = symbols == null || symbols.isEmpty()
                ? loader.listSymbolsOn(asOf)
                : List.copyOf(symbols);
        if (effectiveSymbols.isEmpty()) {
            throw new BizException(ErrorCode.SYS_PARAM_INVALID,
                    "asOf=" + asOf + " 在 market_bar 中无任何 symbol；请先 backfill 或指定 symbols");
        }

        long startMs = System.currentTimeMillis();
        String trace = Objects.toString(TraceIdHolder.get(), "");
        log.info("compute start asOf={} symbols={} factors={} trace={}",
                asOf, effectiveSymbols.size(), selected.size(), trace);

        // 3. 预读所有 symbol 的历史
        int lookback = props.getDefaultLookbackBars();
        Map<String, BarSeries> seriesMap = new HashMap<>(effectiveSymbols.size());
        for (String sym : effectiveSymbols) {
            seriesMap.put(sym, loader.load(sym, asOf, lookback));
        }

        // 4. 计算 + 收集结果
        Instant asOfInstant = asOf.atTime(15, 0).atZone(SHANGHAI).toInstant();
        List<FactorValueRow> rows = new ArrayList<>(effectiveSymbols.size() * selected.size());
        Map<String, Integer> nulledByReason = new HashMap<>();
        List<String> sampleNullSymbols = new ArrayList<>();
        int computed = 0;
        int errors = 0;
        for (String sym : effectiveSymbols) {
            BarSeries series = seriesMap.get(sym);
            // P0 阶段 market 默认推断：6 字头→SH, 0/3 字头→SZ, 8/4 字头→BJ
            String market = inferMarket(sym);
            for (FactorComputer<BarSeries> fc : selected) {
                FactorMetadata m = fc.metadata();
                FactorOutcome outcome;
                try {
                    outcome = fc.computeOutcome(asOfInstant, series, Map.of());
                    if (!outcome.isNull()) {
                        computed++;
                    }
                } catch (RuntimeException ex) {
                    log.warn("factor compute error symbol={} factor={} cause={}", sym, m.id(), ex.toString());
                    outcome = FactorOutcome.nullWith(FactorOutcome.NullReason.UNKNOWN);
                    errors++;
                }
                if (outcome.isNull()) {
                    String reason = outcome.nullReason().name();
                    nulledByReason.merge(reason, 1, Integer::sum);
                    if (sampleNullSymbols.size() < SAMPLE_NULL_LIMIT
                            && !sampleNullSymbols.contains(sym + ":" + m.id())) {
                        sampleNullSymbols.add(sym + ":" + m.id());
                    }
                }
                rows.add(new FactorValueRow(m.id(), m.version(), sym, market, asOf, outcome));
            }
        }

        // 5. 批量写入
        int inserted = repo.insertBatch(rows);
        long elapsed = System.currentTimeMillis() - startMs;

        log.info("compute done asOf={} symbols={} factors={} computed={} nulled={} errors={} inserted={} elapsedMs={} trace={}",
                asOf, effectiveSymbols.size(), selected.size(), computed,
                rows.size() - computed, errors, inserted, elapsed, trace);

        return new FactorBatchStats(
                asOf,
                effectiveSymbols.size(),
                selected.size(),
                rows.size(),
                computed,
                nulledByReason,
                errors,
                inserted,
                elapsed,
                sampleNullSymbols
        );
    }

    private List<FactorComputer<BarSeries>> selectComputers(List<String> factorIds) {
        if (factorIds == null || factorIds.isEmpty()) {
            return List.copyOf(computers.findAll());
        }
        List<FactorComputer<BarSeries>> result = new ArrayList<>(factorIds.size());
        for (String spec : factorIds) {
            // 支持 "id@version" 或纯 "id"（回退到 1.0.0）
            String[] parts = spec.split("@", 2);
            String id = parts[0];
            String version = parts.length > 1 ? parts[1] : "1.0.0";
            FactorComputer<BarSeries> fc = computers.find(id, version)
                    .orElseThrow(() -> new BizException(ErrorCode.SYS_PARAM_INVALID,
                            "未知 factorId: " + spec));
            result.add(fc);
        }
        return result;
    }

    /** 推断 market（与 market-data 服务的规则一致）。 */
    private static String inferMarket(String symbol) {
        if (symbol == null || symbol.isEmpty()) return "UNKNOWN";
        char c = symbol.charAt(0);
        if (c == '6') return "SH";
        if (c == '0' || c == '3') return "SZ";
        if (c == '4' || c == '8' || c == '9') return "BJ";
        return "UNKNOWN";
    }

}
