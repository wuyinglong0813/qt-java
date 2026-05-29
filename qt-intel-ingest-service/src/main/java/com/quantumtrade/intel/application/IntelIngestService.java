package com.quantumtrade.intel.application;

import com.quantumtrade.intel.adapter.clickhouse.IntelEventRepository;
import com.quantumtrade.intel.adapter.dataadapter.DataAdapterClient;
import com.quantumtrade.intel.adapter.dataadapter.DataAdapterClient.NewsItem;
import com.quantumtrade.intel.adapter.kafka.IntelEventProducer;
import com.quantumtrade.intel.config.IntelIngestProperties;
import com.quantumtrade.intel.domain.IntelEvent;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * 情报采集编排：获取股票列表 → 逐只拉新闻 → 标准化 → 写库 + 发 Kafka。
 */
@Service
public class IntelIngestService {

    private static final Logger log = LoggerFactory.getLogger(IntelIngestService.class);

    private final DataAdapterClient dataAdapter;
    private final IntelEventRepository repo;
    private final IntelEventProducer producer;
    private final IntelIngestProperties props;

    public IntelIngestService(DataAdapterClient dataAdapter,
                               IntelEventRepository repo,
                               IntelEventProducer producer,
                               IntelIngestProperties props) {
        this.dataAdapter = dataAdapter;
        this.repo = repo;
        this.producer = producer;
        this.props = props;
    }

    public record IngestStats(int symbols, int events, long elapsedMs) {}

    /** 执行一次全量新闻采集 */
    public IngestStats ingest() {
        long start = System.currentTimeMillis();
        log.info("intel ingest start");

        // 1. 获取 HS300 成分股
        List<String> symbols = dataAdapter.fetchHs300Symbols();
        if (symbols.isEmpty()) {
            log.warn("HS300 symbols unavailable, using fallback list");
            symbols = defaultSymbols();
        }

        // 2. 限制扫描数量
        int maxSymbols = Math.min(symbols.size(), props.getMaxSymbols());
        symbols = symbols.subList(0, maxSymbols);

        int totalEvents = 0;
        long observedMs = Instant.now().toEpochMilli();

        for (String symbol : symbols) {
            try {
                List<NewsItem> news = dataAdapter.fetchNews(symbol, props.getNewsLimit());
                List<IntelEvent> events = new ArrayList<>();
                for (NewsItem item : news) {
                    IntelEvent ev = IntelEvent.fromNews(symbol, item.title(), item.source(),
                            item.publishedAtEpochMs(), observedMs);
                    events.add(ev);
                }

                if (!events.isEmpty()) {
                    repo.insertBatch(events);
                    for (IntelEvent ev : events) {
                        producer.send(ev);
                    }
                    totalEvents += events.size();
                }
            } catch (Exception e) {
                log.warn("ingest failed for symbol={}: {}", symbol, e.toString());
            }

            // 速率控制：每只股票间隔 200ms
            try { Thread.sleep(200); } catch (InterruptedException e) { Thread.currentThread().interrupt(); break; }
        }

        long elapsed = System.currentTimeMillis() - start;
        log.info("intel ingest done: symbols={} events={} elapsedMs={}", symbols.size(), totalEvents, elapsed);
        return new IngestStats(symbols.size(), totalEvents, elapsed);
    }

    /** 默认备选列表（HS300 不可用时） */
    private static List<String> defaultSymbols() {
        return List.of("600519", "000858", "000568", "600809", "000651",
                "600036", "601318", "000333", "600276", "601166",
                "600030", "000002", "600900", "601888", "600585",
                "000001", "002415", "300750", "600031", "601012");
    }
}
