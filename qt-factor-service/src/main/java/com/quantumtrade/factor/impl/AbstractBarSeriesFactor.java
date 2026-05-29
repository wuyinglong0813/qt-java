package com.quantumtrade.factor.impl;

import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.FactorComputer;
import com.quantumtrade.factor.domain.FactorMetadata;
import com.quantumtrade.factor.domain.FactorOutcome;
import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.infra.errors.SysException;
import com.quantumtrade.infra.money.FactorValue;
import java.math.BigDecimal;
// FactorValue 仍在 compute() 返回签名中使用（继承自 FactorComputer SPI），保留 import
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;
import java.util.Objects;

/**
 * P0 阶段所有日频 K 线因子的共同基类。
 *
 * <p>承担：
 * <ol>
 *   <li>泛型 input 固定为 {@link BarSeries}（沪深 300 日频场景）</li>
 *   <li>PIT 校验：{@code series.last().tradeDate <= asOfDate}，违反抛 {@code SysException(FACTOR_PIT_VIOLATION)}</li>
 *   <li>缺失数据短路：series 为空 → {@code INSUFFICIENT_BARS}</li>
 *   <li>异常容错：子类抛 {@code ArithmeticException} → {@code UNKNOWN}（不阻断批次）</li>
 *   <li>结果转 {@link FactorValue}，scale = 6（由 FactorValue 强制）</li>
 * </ol>
 *
 * <p>子类只需实现 {@link #doCompute(BarSeries)}，返回 {@link FactorOutcome}。
 */
public abstract class AbstractBarSeriesFactor implements FactorComputer<BarSeries> {

    protected static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    protected static final RoundingMode RM = RoundingMode.HALF_UP;
    /** 中间计算的最小精度（最终值由 FactorValue 截到 scale=6）。 */
    protected static final int SCALE = 10;

    private final FactorMetadata metadata;

    protected AbstractBarSeriesFactor(FactorMetadata metadata) {
        this.metadata = Objects.requireNonNull(metadata, "factor metadata 不能为 null");
    }

    @Override
    public final FactorMetadata metadata() {
        return metadata;
    }

    @Override
    public final FactorValue compute(Instant asOf, BarSeries input, Map<String, Object> hints) {
        return computeOutcome(asOf, input, hints).toFactorValue();
    }

    @Override
    public final FactorOutcome computeOutcome(Instant asOf, BarSeries input, Map<String, Object> hints) {
        Objects.requireNonNull(asOf);
        Objects.requireNonNull(input);

        if (input.isEmpty()) {
            return FactorOutcome.nullWith(FactorOutcome.NullReason.INSUFFICIENT_BARS);
        }

        // PIT 校验：bar 末日 ≤ asOf 日历自然日
        LocalDate asOfDate = asOf.atZone(SHANGHAI).toLocalDate();
        LocalDate lastBarDate = input.last().tradeDate();
        if (lastBarDate.isAfter(asOfDate)) {
            throw new SysException(ErrorCode.SYS_INTERNAL_ERROR,
                    "FACTOR_PIT_VIOLATION: factor=" + metadata.id()
                            + " asOf=" + asOfDate + " lastBar=" + lastBarDate
                            + "（bar 数据超过 PIT 时间，未来函数泄露）");
        }

        try {
            return doCompute(input);
        } catch (ArithmeticException ex) {
            return FactorOutcome.nullWith(FactorOutcome.NullReason.DIVIDE_BY_ZERO);
        }
    }

    /**
     * 子类实现：用已经 PIT 校验过的 series 计算因子。
     *
     * <p>子类不需要再校验 series.isEmpty()，但需要自己处理 {@code series.size() < window} 的情况，
     * 返回 {@code INSUFFICIENT_BARS}。
     */
    protected abstract FactorOutcome doCompute(BarSeries series);

    /** 用于子类计算结果时统一保留中间精度。 */
    protected static BigDecimal scaled(BigDecimal v) {
        return v.setScale(SCALE, RM);
    }
}
