package com.quantumtrade.market.application;

import com.quantumtrade.market.adapter.clickhouse.MarketBarQueryRepository;
import com.quantumtrade.market.web.dto.MarketBarDto;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.springframework.stereotype.Service;

/** 行情只读查询（ClickHouse market_bar）。 */
@Service
public class MarketBarQueryService {

    private final MarketBarQueryRepository repo;

    public MarketBarQueryService(MarketBarQueryRepository repo) {
        this.repo = Objects.requireNonNull(repo);
    }

    /** 指定交易日的全部日 K（沪深 300 demo 宇宙）。 */
    public List<MarketBarDto> listByTradeDate(LocalDate tradeDate) {
        Objects.requireNonNull(tradeDate);
        return repo.listByTradeDate(tradeDate);
    }

    /** 单只标的的历史日 K（含 from/to，升序）。 */
    public List<MarketBarDto> history(String symbol, LocalDate from, LocalDate to) {
        Objects.requireNonNull(symbol);
        Objects.requireNonNull(from);
        Objects.requireNonNull(to);
        if (from.isAfter(to)) {
            throw new IllegalArgumentException("from > to");
        }
        return repo.history(symbol, from, to);
    }
}
