package com.quantumtrade.market.infrastructure;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import com.quantumtrade.market.domain.MarketBarFetcher;
import com.quantumtrade.market.domain.SymbolRef;
import java.time.Duration;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * 沪深 300 成分股缓存。
 *
 * <p>成分股按周/月调整，没必要每次拉数都查 AKShare。
 * 默认 TTL 24h，可通过 ``qt.market.hs300.cache-ttl-hours`` 调整。
 */
@Component
public class Hs300SymbolCache {

    private static final Logger log = LoggerFactory.getLogger(Hs300SymbolCache.class);
    private static final String CACHE_KEY = "HS300";

    private final MarketBarFetcher fetcher;
    private final Cache<String, List<SymbolRef>> cache;
    /** 派生缓存：六位代码集合，O(1) 查询，刷新时一起更新。 */
    private final AtomicReference<Set<String>> symbolSetRef = new AtomicReference<>(Set.of());

    public Hs300SymbolCache(MarketBarFetcher fetcher,
                            @Value("${qt.market.hs300.cache-ttl-hours:24}") long ttlHours) {
        this.fetcher = Objects.requireNonNull(fetcher);
        this.cache = Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofHours(ttlHours))
                .maximumSize(1)
                .build();
    }

    /** 获取沪深 300 成分股代码集合（六位代码）。 */
    public Set<String> symbols() {
        ensureLoaded();
        return symbolSetRef.get();
    }

    /** 显式刷新（绕过 TTL），用于运维或定时任务。 */
    public void refresh() {
        List<SymbolRef> fresh = fetcher.fetchHs300Constituents();
        cache.put(CACHE_KEY, fresh);
        rebuildSet(fresh);
        log.info("hs300 cache refreshed size={}", fresh.size());
    }

    private void ensureLoaded() {
        cache.get(CACHE_KEY, k -> {
            List<SymbolRef> fresh = fetcher.fetchHs300Constituents();
            rebuildSet(fresh);
            log.info("hs300 cache loaded size={}", fresh.size());
            return fresh;
        });
    }

    private void rebuildSet(List<SymbolRef> refs) {
        Set<String> s = new HashSet<>(refs.size() * 2);
        for (SymbolRef r : refs) {
            s.add(r.symbol());
        }
        symbolSetRef.set(Set.copyOf(s));
    }
}
