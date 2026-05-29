package com.quantumtrade.market.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;

/**
 * 行情 K 线查询 DTO（只读，供前端 list/detail 展示）。
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record MarketBarDto(
        String symbol,
        String market,
        String tradeDate,
        BigDecimal open,
        BigDecimal high,
        BigDecimal low,
        BigDecimal close,
        long volume,
        BigDecimal amount,
        boolean suspended,
        int dailyLimit,
        String source
) {
}
