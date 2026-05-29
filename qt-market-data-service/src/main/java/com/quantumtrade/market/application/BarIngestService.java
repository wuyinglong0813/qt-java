package com.quantumtrade.market.application;

import com.quantumtrade.infra.errors.BizException;
import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.infra.time.TradingCalendarService;
import com.quantumtrade.infra.trace.TraceIdHolder;
import com.quantumtrade.market.adapter.clickhouse.MarketBarRepository;
import com.quantumtrade.market.adapter.kafka.MarketBarProducer;
import com.quantumtrade.market.config.MarketIngestProperties;
import com.quantumtrade.market.domain.MarketBar;
import com.quantumtrade.market.domain.MarketBarFetcher;
import com.quantumtrade.market.infrastructure.Hs300SymbolCache;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 日级行情接入业务编排。
 *
 * <p>流程: PIT 校验 → 拉沪深 300 成分股 → 拉今日全 A 快照 → 过滤 → 落 ClickHouse → 发 Kafka。
 * 流程内任何步骤失败立即终止；本服务幂等性靠 ClickHouse ReplacingMergeTree 引擎层保证。
 */
@Service
public class BarIngestService {

    private static final Logger log = LoggerFactory.getLogger(BarIngestService.class);
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    /** 最小放行时间：收盘后 5 分钟。 */
    private static final LocalTime POST_CLOSE_GATE = LocalTime.of(15, 5);

    private final MarketBarFetcher fetcher;
    private final Hs300SymbolCache hs300;
    private final MarketBarRepository repo;
    private final MarketBarProducer producer;
    private final MarketIngestProperties ingestProps;
    private final TradingCalendarService calendar;
    private final Clock clock;

    public BarIngestService(MarketBarFetcher fetcher,
                            Hs300SymbolCache hs300,
                            MarketBarRepository repo,
                            MarketBarProducer producer,
                            MarketIngestProperties ingestProps,
                            TradingCalendarService calendar,
                            Clock clock) {
        this.fetcher = Objects.requireNonNull(fetcher);
        this.hs300 = Objects.requireNonNull(hs300);
        this.repo = Objects.requireNonNull(repo);
        this.producer = Objects.requireNonNull(producer);
        this.ingestProps = Objects.requireNonNull(ingestProps);
        this.calendar = Objects.requireNonNull(calendar);
        this.clock = Objects.requireNonNull(clock);
    }

    /**
     * 历史回填：按交易日历，从 from 到 to (含)，逐日调用 {@link #ingestDailyHs300}。
     *
     * <p>调用方场景：阶段 B 因子计算前，灌入 fixture 历史数据让 MA/RSI/MACD 有足够窗口。
     * 真实接口模式下，因 AKShare 实时接口只能拿"今日"快照，仅有当日数据真实，其余日期等价当日快照。
     *
     * @return 回填统计
     */
    public BackfillStats backfillRange(LocalDate from, LocalDate to) {
        Objects.requireNonNull(from);
        Objects.requireNonNull(to);
        if (from.isAfter(to)) {
            throw new BizException(ErrorCode.SYS_PARAM_INVALID, "from > to");
        }
        long startMs = System.currentTimeMillis();
        List<LocalDate> tradingDays = calendar.tradingDaysBetween(from, to);

        // 临时打开 allow-intraday 防止盘中保护拒绝；backfill 是显式的运维动作。
        int daysOk = 0;
        int totalInserted = 0;
        int totalSent = 0;
        List<String> failures = new ArrayList<>();
        for (LocalDate d : tradingDays) {
            try {
                IngestStats s = ingestDailyHs300Internal(d, /*skipIntradayGuard=*/ true);
                totalInserted += s.inserted();
                totalSent += s.sent();
                daysOk++;
            } catch (RuntimeException ex) {
                log.warn("backfill day {} failed: {}", d, ex.toString());
                failures.add(d + ":" + ex.getMessage());
            }
        }
        long elapsed = System.currentTimeMillis() - startMs;
        log.info("backfill done from={} to={} tradingDays={} ok={} inserted={} sent={} failed={} elapsedMs={}",
                from, to, tradingDays.size(), daysOk, totalInserted, totalSent, failures.size(), elapsed);
        return new BackfillStats(from, to, tradingDays.size(), daysOk, totalInserted, totalSent,
                failures, elapsed);
    }

    /**
     * 拉取指定交易日的沪深 300 行情。
     *
     * @param tradeDate 业务交易日（PIT 锚点）
     * @return 接入统计
     */
    public IngestStats ingestDailyHs300(LocalDate tradeDate) {
        return ingestDailyHs300Internal(tradeDate, /*skipIntradayGuard=*/ false);
    }

    private IngestStats ingestDailyHs300Internal(LocalDate tradeDate, boolean skipIntradayGuard) {
        Objects.requireNonNull(tradeDate, "tradeDate 不能为 null");
        if (!skipIntradayGuard) {
            guardIntraday(tradeDate);
        }

        long startMs = System.currentTimeMillis();
        String trace = Objects.toString(TraceIdHolder.get(), "");

        Set<String> hs300Symbols = hs300.symbols();
        if (hs300Symbols.isEmpty()) {
            throw new BizException(ErrorCode.EXT_AKSHARE_ERROR, "沪深 300 成分股列表为空");
        }

        List<MarketBar> all = fetcher.fetchDailyBars(tradeDate);
        List<MarketBar> filtered = new ArrayList<>(hs300Symbols.size());
        for (MarketBar b : all) {
            if (hs300Symbols.contains(b.symbol())) {
                filtered.add(b);
            }
        }

        if (filtered.isEmpty()) {
            throw new BizException(
                    ErrorCode.EXT_AKSHARE_ERROR,
                    "全 A 快照中未匹配到任何沪深 300 成分股 (fetched=" + all.size() + ")");
        }

        int inserted = repo.insertBatch(filtered);
        int sent = producer.sendAll(filtered);

        long elapsed = System.currentTimeMillis() - startMs;
        log.info("ingest done tradeDate={} fetched={} matched={} inserted={} sent={} elapsedMs={} trace={}",
                tradeDate, all.size(), filtered.size(), inserted, sent, elapsed, trace);

        return new IngestStats(tradeDate, all.size(), filtered.size(), inserted, sent, elapsed);
    }

    /** 盘中防护：未到 15:05 拒绝（除非 allow-intraday=true）。 */
    private void guardIntraday(LocalDate tradeDate) {
        if (ingestProps.allowIntraday()) {
            return;
        }
        ZonedDateTime now = ZonedDateTime.ofInstant(clock.instant(), SHANGHAI);
        if (now.toLocalDate().isEqual(tradeDate) && now.toLocalTime().isBefore(POST_CLOSE_GATE)) {
            throw new BizException(
                    ErrorCode.SYS_PARAM_INVALID,
                    "未到收盘窗口 15:05，禁止盘中拉数；调试请设置 qt.market.ingest.allow-intraday=true");
        }
    }

    /** 接入统计。 */
    public record IngestStats(
            LocalDate tradeDate,
            int fetched,
            int matched,
            int inserted,
            int sent,
            long elapsedMs
    ) {
    }

    /** 回填统计。 */
    public record BackfillStats(
            LocalDate from,
            LocalDate to,
            int tradingDays,
            int daysOk,
            int totalInserted,
            int totalSent,
            List<String> failures,
            long elapsedMs
    ) {
    }
}
