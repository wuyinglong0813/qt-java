package com.quantumtrade.market.domain;

import com.quantumtrade.infra.money.Price;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.Objects;

/**
 * 一条 K 线领域对象。
 *
 * <p>价格全部为<b>不复权</b>原值（对齐 Avro schema 约定）；
 * 业务字段全部走 {@link BigDecimal}/{@link Price}，禁止 double/float。
 *
 * <p>不可变。用静态工厂 + builder 构造，避免 6 个构造参数歧义。
 */
public final class MarketBar {

    /** 6 位股票代码。 */
    private final String symbol;
    private final Market market;
    private final IntervalUnit interval;
    /** K 线时间戳（一般为 K 线收盘时刻，Asia/Shanghai）。 */
    private final Instant ts;

    private final Price open;
    private final Price high;
    private final Price low;
    private final Price close;
    private final Price preClose;

    /** 成交量 (股)。 */
    private final long volume;
    /** 成交额 (元)，scale=2。 */
    private final BigDecimal amount;

    /** 是否停牌。 */
    private final boolean suspended;
    /** -1=跌停, 0=正常, 1=涨停。 */
    private final int dailyLimit;

    /** 数据源标识，如 akshare。 */
    private final String source;
    /** 入库时间，监控延迟。 */
    private final Instant ingestAt;

    /** 涨停价（可选，可为 null）。 */
    private final Price limitUp;
    /** 跌停价（可选，可为 null）。 */
    private final Price limitDown;

    private MarketBar(Builder b) {
        this.symbol = Objects.requireNonNull(b.symbol, "symbol");
        this.market = Objects.requireNonNull(b.market, "market");
        this.interval = Objects.requireNonNull(b.interval, "interval");
        this.ts = Objects.requireNonNull(b.ts, "ts");
        this.open = Objects.requireNonNull(b.open, "open");
        this.high = Objects.requireNonNull(b.high, "high");
        this.low = Objects.requireNonNull(b.low, "low");
        this.close = Objects.requireNonNull(b.close, "close");
        this.preClose = Objects.requireNonNull(b.preClose, "preClose");
        this.volume = b.volume;
        this.amount = Objects.requireNonNull(b.amount, "amount");
        this.suspended = b.suspended;
        this.dailyLimit = b.dailyLimit;
        this.source = Objects.requireNonNull(b.source, "source");
        this.ingestAt = Objects.requireNonNull(b.ingestAt, "ingestAt");
        this.limitUp = b.limitUp;
        this.limitDown = b.limitDown;
        if (volume < 0L) {
            throw new IllegalArgumentException("volume must be >= 0, got " + volume);
        }
        if (dailyLimit < -1 || dailyLimit > 1) {
            throw new IllegalArgumentException("dailyLimit must be in [-1, 1], got " + dailyLimit);
        }
    }

    public static Builder builder() {
        return new Builder();
    }

    public String symbol() {
        return symbol;
    }

    public Market market() {
        return market;
    }

    public IntervalUnit interval() {
        return interval;
    }

    public Instant ts() {
        return ts;
    }

    public Price open() {
        return open;
    }

    public Price high() {
        return high;
    }

    public Price low() {
        return low;
    }

    public Price close() {
        return close;
    }

    public Price preClose() {
        return preClose;
    }

    public long volume() {
        return volume;
    }

    public BigDecimal amount() {
        return amount;
    }

    public boolean suspended() {
        return suspended;
    }

    public int dailyLimit() {
        return dailyLimit;
    }

    public String source() {
        return source;
    }

    public Instant ingestAt() {
        return ingestAt;
    }

    public Price limitUp() {
        return limitUp;
    }

    public Price limitDown() {
        return limitDown;
    }

    public static final class Builder {
        private String symbol;
        private Market market;
        private IntervalUnit interval;
        private Instant ts;
        private Price open;
        private Price high;
        private Price low;
        private Price close;
        private Price preClose;
        private long volume;
        private BigDecimal amount;
        private boolean suspended;
        private int dailyLimit;
        private String source;
        private Instant ingestAt;
        private Price limitUp;
        private Price limitDown;

        public Builder symbol(String v) { this.symbol = v; return this; }
        public Builder market(Market v) { this.market = v; return this; }
        public Builder interval(IntervalUnit v) { this.interval = v; return this; }
        public Builder ts(Instant v) { this.ts = v; return this; }
        public Builder open(Price v) { this.open = v; return this; }
        public Builder high(Price v) { this.high = v; return this; }
        public Builder low(Price v) { this.low = v; return this; }
        public Builder close(Price v) { this.close = v; return this; }
        public Builder preClose(Price v) { this.preClose = v; return this; }
        public Builder volume(long v) { this.volume = v; return this; }
        public Builder amount(BigDecimal v) { this.amount = v; return this; }
        public Builder suspended(boolean v) { this.suspended = v; return this; }
        public Builder dailyLimit(int v) { this.dailyLimit = v; return this; }
        public Builder source(String v) { this.source = v; return this; }
        public Builder ingestAt(Instant v) { this.ingestAt = v; return this; }
        public Builder limitUp(Price v) { this.limitUp = v; return this; }
        public Builder limitDown(Price v) { this.limitDown = v; return this; }

        public MarketBar build() {
            return new MarketBar(this);
        }
    }
}
