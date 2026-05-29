package com.quantumtrade.market.schedule;

import com.quantumtrade.infra.time.TradingCalendarService;
import com.quantumtrade.infra.trace.TraceIdHolder;
import com.quantumtrade.market.application.BarIngestService;
import com.quantumtrade.market.config.MarketScheduleProperties;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 日级行情自动接入。
 *
 * <p>默认<b>关闭</b>。生产开启方式：``qt.market.schedule.enabled=true``。
 * <p>默认触发：工作日 15:35（A 股收盘 + 5 min）。
 */
@Component
@ConditionalOnProperty(prefix = "qt.market.schedule", name = "enabled", havingValue = "true")
public class DailyIngestScheduler {

    private static final Logger log = LoggerFactory.getLogger(DailyIngestScheduler.class);
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final BarIngestService ingest;
    private final TradingCalendarService calendar;
    private final Clock clock;

    public DailyIngestScheduler(BarIngestService ingest,
                                TradingCalendarService calendar,
                                Clock clock,
                                MarketScheduleProperties props) {
        this.ingest = Objects.requireNonNull(ingest);
        this.calendar = Objects.requireNonNull(calendar);
        this.clock = Objects.requireNonNull(clock);
        log.info("DailyIngestScheduler enabled cron={}", props.cron());
    }

    @Scheduled(cron = "${qt.market.schedule.cron}", zone = "Asia/Shanghai")
    public void runDailyIngest() {
        LocalDate today = LocalDate.now(clock.withZone(SHANGHAI));
        if (!calendar.isTradingDay(today)) {
            log.info("today {} 不是交易日，跳过", today);
            return;
        }
        TraceIdHolder.setOrGenerate(null);
        try {
            BarIngestService.IngestStats s = ingest.ingestDailyHs300(today);
            log.info("scheduled ingest done tradeDate={} matched={} elapsedMs={}",
                    s.tradeDate(), s.matched(), s.elapsedMs());
        } catch (Exception ex) {
            log.error("scheduled ingest 失败 tradeDate={}", today, ex);
        } finally {
            TraceIdHolder.clear();
        }
    }
}
