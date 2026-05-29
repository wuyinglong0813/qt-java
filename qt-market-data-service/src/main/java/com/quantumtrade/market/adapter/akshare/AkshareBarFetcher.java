package com.quantumtrade.market.adapter.akshare;

import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.infra.errors.ExternalException;
import com.quantumtrade.infra.money.Price;
import com.quantumtrade.infra.trace.TraceIdHolder;
import com.quantumtrade.market.application.BarCleaner;
import com.quantumtrade.market.domain.IntervalUnit;
import com.quantumtrade.market.domain.Market;
import com.quantumtrade.market.domain.MarketBar;
import com.quantumtrade.market.domain.MarketBarFetcher;
import com.quantumtrade.market.domain.SymbolRef;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

/**
 * AKShare 实现：通过 HTTP 调 qt-data-adapter (Python :4081)。
 *
 * <p>责任：调外网 + 类型转换 + 委托清洗。<b>不</b>做 PIT 校验、不落库、不发 MQ。
 */
@Component
public class AkshareBarFetcher implements MarketBarFetcher {

    private static final Logger log = LoggerFactory.getLogger(AkshareBarFetcher.class);

    private static final String SNAPSHOT_PATH = "/akshare/snapshot/a-shares";
    private static final String HS300_PATH = "/akshare/constituents/hs300";
    private static final String SOURCE = "akshare";
    private static final String PROVIDER = "akshare";

    private final RestClient client;
    private final BarCleaner cleaner;
    private final Clock clock;

    public AkshareBarFetcher(@Qualifier("akshareRestClient") RestClient client,
                             BarCleaner cleaner,
                             Clock clock) {
        this.client = Objects.requireNonNull(client);
        this.cleaner = Objects.requireNonNull(cleaner);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public List<SymbolRef> fetchHs300Constituents() {
        AkshareHs300Dto dto = call(HS300_PATH, AkshareHs300Dto.class, "hs300");
        if (dto == null || dto.items() == null || dto.items().isEmpty()) {
            throw new ExternalException(
                    ErrorCode.EXT_AKSHARE_ERROR, PROVIDER,
                    "AKShare 返回空沪深 300 列表");
        }
        List<SymbolRef> out = new ArrayList<>(dto.items().size());
        for (AkshareHs300Dto.Item it : dto.items()) {
            try {
                out.add(new SymbolRef(it.symbol(), Market.valueOf(it.market())));
            } catch (IllegalArgumentException ex) {
                log.warn("跳过非法成分股 symbol={} market={}", it.symbol(), it.market());
            }
        }
        return Collections.unmodifiableList(out);
    }

    @Override
    public List<MarketBar> fetchDailyBars(LocalDate tradeDate) {
        // 把 tradeDate 透传给 data-adapter；fixture 模式下用作 seed，真实接口侧暂时忽略。
        AkshareSnapshotDto dto = call(SNAPSHOT_PATH + "?date=" + tradeDate,
                AkshareSnapshotDto.class, "snapshot");
        if (dto == null || dto.items() == null) {
            throw new ExternalException(
                    ErrorCode.EXT_AKSHARE_ERROR, PROVIDER,
                    "AKShare 返回空快照");
        }
        Instant ts = tradeDate.atTime(LocalTime.of(15, 0)).atZone(ZoneId.of("Asia/Shanghai")).toInstant();
        Instant ingestAt = clock.instant();

        List<MarketBar> out = new ArrayList<>(dto.items().size());
        int parseErr = 0;
        for (AkshareSnapshotDto.Item it : dto.items()) {
            try {
                Market market = Market.valueOf(it.market());
                Price open = Price.of(new BigDecimal(it.open()));
                Price high = Price.of(new BigDecimal(it.high()));
                Price low = Price.of(new BigDecimal(it.low()));
                Price close = Price.of(new BigDecimal(it.close()));
                Price preClose = Price.of(new BigDecimal(it.preClose()));
                BigDecimal amount = new BigDecimal(it.amount());

                MarketBar raw = MarketBar.builder()
                        .symbol(it.symbol())
                        .market(market)
                        .interval(IntervalUnit.DAILY)
                        .ts(ts)
                        .open(open)
                        .high(high)
                        .low(low)
                        .close(close)
                        .preClose(preClose)
                        .volume(it.volume())
                        .amount(amount)
                        .source(SOURCE)
                        .ingestAt(ingestAt)
                        .build();
                out.add(cleaner.clean(raw, it.name()));
            } catch (IllegalArgumentException | NullPointerException ex) {
                parseErr++;
                if (parseErr <= 5) {
                    log.warn("跳过无法解析的行情: symbol={} reason={}", it.symbol(), ex.toString());
                }
            }
        }
        log.info("akshare snapshot parsed total={} parseError={} tradeDate={} trace={}",
                out.size(), parseErr, tradeDate, Objects.toString(TraceIdHolder.get(), ""));
        return Collections.unmodifiableList(out);
    }

    private <T> T call(String path, Class<T> type, String op) {
        try {
            return client.get()
                    .uri(path)
                    .header("X-Trace-Id", Objects.toString(TraceIdHolder.get(), ""))
                    .retrieve()
                    .body(type);
        } catch (RestClientException ex) {
            throw new ExternalException(
                    ErrorCode.EXT_AKSHARE_ERROR, PROVIDER,
                    "AKShare " + op + " 调用失败: " + ex.getMessage(),
                    ex);
        }
    }
}
