package com.quantumtrade.intel.schedule;

import com.quantumtrade.intel.application.IntelIngestService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 定时情报采集（默认关闭，需配置 qt.intel.schedule.enabled=true）。
 */
@Component
@ConditionalOnProperty(name = "qt.intel.schedule.enabled", havingValue = "true")
public class DailyIntelIngestScheduler {

    private static final Logger log = LoggerFactory.getLogger(DailyIntelIngestScheduler.class);
    private final IntelIngestService service;

    public DailyIntelIngestScheduler(IntelIngestService service) {
        this.service = service;
    }

    @Scheduled(cron = "${qt.intel.schedule.cron:0 0 16 ? * MON-FRI}")
    public void scheduledIngest() {
        log.info("scheduled intel ingest triggered");
        try {
            IntelIngestService.IngestStats stats = service.ingest();
            log.info("scheduled intel ingest done: symbols={} events={} elapsedMs={}",
                    stats.symbols(), stats.events(), stats.elapsedMs());
        } catch (Exception e) {
            log.error("scheduled intel ingest failed", e);
        }
    }
}
