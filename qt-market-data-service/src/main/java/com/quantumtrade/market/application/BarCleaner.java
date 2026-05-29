package com.quantumtrade.market.application;

import com.quantumtrade.infra.money.Price;
import com.quantumtrade.market.domain.MarketBar;
import java.math.BigDecimal;
import java.math.RoundingMode;
import org.springframework.stereotype.Component;

/**
 * 行情清洗：识别停牌 / 涨跌停状态，计算理论涨跌停价。
 *
 * <p><b>不</b>做复权处理（Avro schema 约定：价格全部不复权 + 因子分离）。
 */
@Component
public class BarCleaner {

    /** 主板涨跌停 ±10%。 */
    private static final BigDecimal MAIN_BOARD_LIMIT_PCT = new BigDecimal("0.10");
    /** ST 股票 ±5%。 */
    private static final BigDecimal ST_LIMIT_PCT = new BigDecimal("0.05");
    /** 创业板 / 科创板 ±20% (注册制后)。 */
    private static final BigDecimal REGISTRATION_LIMIT_PCT = new BigDecimal("0.20");

    /** 与 limit 价比较的容差，单位"分"。 */
    private static final BigDecimal LIMIT_EPSILON = new BigDecimal("0.005");

    /**
     * 给原始 K 线打上 suspended / dailyLimit / limitUp / limitDown。
     *
     * @param raw  原始 K 线（尚未填 suspended/dailyLimit）
     * @param name 股票名称，仅用于 ST 识别；不向外打 log
     * @return 清洗后的不可变副本
     */
    public MarketBar clean(MarketBar raw, String name) {
        boolean suspended = isSuspended(raw);
        BigDecimal limitPct = resolveLimitPct(raw.symbol(), name);
        Price limitUp = roundLimit(raw.preClose().value(), limitPct, true);
        Price limitDown = roundLimit(raw.preClose().value(), limitPct, false);
        int dailyLimit = suspended ? 0 : detectDailyLimit(raw.close().value(), limitUp.value(), limitDown.value());

        return MarketBar.builder()
                .symbol(raw.symbol())
                .market(raw.market())
                .interval(raw.interval())
                .ts(raw.ts())
                .open(raw.open())
                .high(raw.high())
                .low(raw.low())
                .close(raw.close())
                .preClose(raw.preClose())
                .volume(raw.volume())
                .amount(raw.amount())
                .suspended(suspended)
                .dailyLimit(dailyLimit)
                .source(raw.source())
                .ingestAt(raw.ingestAt())
                .limitUp(limitUp)
                .limitDown(limitDown)
                .build();
    }

    /**
     * 停牌判定：成交量 = 0 且 OHLC 全 0（或缺失被归 0）。
     *
     * <p>注意：一字板（封单到底）成交量可能 > 0 也可能 = 0，但 OHLC 不会全 0，故不会误判。
     */
    boolean isSuspended(MarketBar raw) {
        if (raw.volume() != 0L) {
            return false;
        }
        return raw.open().value().compareTo(BigDecimal.ZERO) == 0
                && raw.high().value().compareTo(BigDecimal.ZERO) == 0
                && raw.low().value().compareTo(BigDecimal.ZERO) == 0
                && raw.close().value().compareTo(BigDecimal.ZERO) == 0;
    }

    BigDecimal resolveLimitPct(String symbol, String name) {
        // 创业板 (300/301) / 科创板 (688) 注册制后 ±20%
        String prefix3 = symbol.substring(0, 3);
        if ("300".equals(prefix3) || "301".equals(prefix3) || "688".equals(prefix3)) {
            return REGISTRATION_LIMIT_PCT;
        }
        // ST / *ST 标识来自名称（AKShare 名称字段带 "ST"/"*ST" 前缀）
        if (name != null && (name.startsWith("ST") || name.startsWith("*ST"))) {
            return ST_LIMIT_PCT;
        }
        return MAIN_BOARD_LIMIT_PCT;
    }

    Price roundLimit(BigDecimal preClose, BigDecimal limitPct, boolean upper) {
        if (preClose.compareTo(BigDecimal.ZERO) == 0) {
            return Price.ZERO;
        }
        BigDecimal delta = preClose.multiply(limitPct);
        BigDecimal raw = upper ? preClose.add(delta) : preClose.subtract(delta);
        // A 股价格 tick = 0.01，向 HALF_UP scale=2，然后再扩到 Price.SCALE=4
        BigDecimal tick = raw.setScale(2, RoundingMode.HALF_UP);
        return Price.of(tick);
    }

    int detectDailyLimit(BigDecimal close, BigDecimal limitUp, BigDecimal limitDown) {
        if (close.compareTo(limitUp.subtract(LIMIT_EPSILON)) >= 0) {
            return 1;
        }
        if (close.compareTo(limitDown.add(LIMIT_EPSILON)) <= 0) {
            return -1;
        }
        return 0;
    }
}
