package com.quantumtrade.market.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.quantumtrade.infra.money.Price;
import com.quantumtrade.market.domain.IntervalUnit;
import com.quantumtrade.market.domain.Market;
import com.quantumtrade.market.domain.MarketBar;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class BarCleanerTest {

    private final BarCleaner cleaner = new BarCleaner();

    @Test
    void detect_main_board_limit_up() {
        MarketBar raw = bar("600519", Market.SH, "10.00", "11.00", "11.00", "11.00", 10000L);
        MarketBar cleaned = cleaner.clean(raw, "贵州茅台");
        assertThat(cleaned.dailyLimit()).isEqualTo(1);
        assertThat(cleaned.suspended()).isFalse();
        // 10.00 * 1.10 = 11.00
        assertThat(cleaned.limitUp().value()).isEqualByComparingTo("11.00");
        assertThat(cleaned.limitDown().value()).isEqualByComparingTo("9.00");
    }

    @Test
    void detect_st_5pct_limit_down() {
        // ST 股票 preClose=10 → 跌停价 9.50
        MarketBar raw = bar("600001", Market.SH, "10.00", "10.20", "9.50", "9.50", 5000L);
        MarketBar cleaned = cleaner.clean(raw, "ST 测试");
        assertThat(cleaned.dailyLimit()).isEqualTo(-1);
        assertThat(cleaned.limitUp().value()).isEqualByComparingTo("10.50");
        assertThat(cleaned.limitDown().value()).isEqualByComparingTo("9.50");
    }

    @Test
    void detect_registration_20pct_limit_up_chinext() {
        // 创业板 300xxx ±20%，preClose=100
        MarketBar raw = barWithPreClose("300750", Market.SZ, "100.00",
                "100.00", "120.00", "120.00", "120.00", 30000L);
        MarketBar cleaned = cleaner.clean(raw, "宁德时代");
        assertThat(cleaned.dailyLimit()).isEqualTo(1);
        assertThat(cleaned.limitUp().value()).isEqualByComparingTo("120.00");
        assertThat(cleaned.limitDown().value()).isEqualByComparingTo("80.00");
    }

    @Test
    void detect_suspension_volume_zero_and_ohlc_zero() {
        MarketBar raw = bar("601990", Market.SH, "0", "0", "0", "0", 0L);
        MarketBar cleaned = cleaner.clean(raw, "南京证券");
        assertThat(cleaned.suspended()).isTrue();
        assertThat(cleaned.dailyLimit()).isEqualTo(0);
    }

    @Test
    void normal_bar_no_limit() {
        // preClose=1500 → 涨停 1650 / 跌停 1350，close 1510 在中间
        MarketBar raw = barWithPreClose("600519", Market.SH, "1500.00",
                "1500.00", "1520.00", "1490.00", "1510.00", 12345L);
        MarketBar cleaned = cleaner.clean(raw, "贵州茅台");
        assertThat(cleaned.dailyLimit()).isEqualTo(0);
        assertThat(cleaned.suspended()).isFalse();
    }

    @Test
    void zero_volume_with_normal_close_is_not_suspended() {
        // 一字板：volume=0 但 OHLC 不全 0（这里假设有 close 价格）
        MarketBar raw = bar("600519", Market.SH, "10.00", "11.00", "11.00", "11.00", 0L);
        MarketBar cleaned = cleaner.clean(raw, "贵州茅台");
        assertThat(cleaned.suspended()).isFalse();
    }

    private MarketBar bar(String symbol, Market market, String open, String high,
                          String low, String close, long volume) {
        return barWithPreClose(symbol, market, "10.00", open, high, low, close, volume);
    }

    private MarketBar barWithPreClose(String symbol, Market market, String preClose,
                                      String open, String high, String low, String close,
                                      long volume) {
        return MarketBar.builder()
                .symbol(symbol)
                .market(market)
                .interval(IntervalUnit.DAILY)
                .ts(Instant.parse("2026-05-25T07:00:00Z"))
                .open(Price.of(open))
                .high(Price.of(high))
                .low(Price.of(low))
                .close(Price.of(close))
                .preClose(Price.of(preClose))
                .volume(volume)
                .amount(new BigDecimal("0.00"))
                .source("test")
                .ingestAt(Instant.parse("2026-05-25T07:30:00Z"))
                .build();
    }
}
