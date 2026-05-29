package com.quantumtrade.factor.domain;

import java.time.Instant;
import java.util.Map;

import com.quantumtrade.infra.money.FactorValue;

/* 设计权衡说明（不改 SPI 主签名）：
 * - {@link #compute} 返回 {@link FactorValue}，对接基础设施层（落库、跨服务传输）；
 *   信息有损：null 只有"是否为空"语义，无 nullReason。
 * - 因此追加 default 方法 {@link #computeOutcome}，返回完整 {@link FactorOutcome}，
 *   含 nullReason，便于编排层（FactorComputeService）做精细化统计。
 * - 基类 {@code AbstractBarSeriesFactor} 同时重写两者，保证语义一致。
 */

/**
 * 因子计算 SPI。
 *
 * <p>实现规约（规约第 5.2 节）：
 * <ul>
 *   <li>单一职责，纯函数语义：相同输入 + 相同 {@code asOf} 必须输出相同结果</li>
 *   <li>禁止在因子实现中调用外部 IO（DB / 网络 / 文件系统）</li>
 *   <li>禁止读取 {@code asOf} 之后的数据，违反者必须在内部 fail-fast 抛出
 *       {@link com.quantumtrade.infra.errors.SysException}（错误码 FACTOR_PIT_VIOLATION）</li>
 *   <li>缺失值按 {@link FactorMetadata#nullPolicy()} 处理；不可表达时返回 {@link FactorValue#nullValue()}</li>
 * </ul>
 *
 * @param <I> 输入快照类型（如 K 线序列、特征向量），由具体因子约定
 */
public interface FactorComputer<I> {

    /** 关联的因子元数据（一对一绑定）。 */
    FactorMetadata metadata();

    /**
     * 计算因子值。
     *
     * @param asOf  PIT 时间，禁止读取 {@code > asOf} 的数据
     * @param input 上游数据快照
     * @param hints 额外提示（如行业 / 复权方式），缺省传 {@link Map#of()}
     */
    FactorValue compute(Instant asOf, I input, Map<String, Object> hints);

    /**
     * 计算因子值，返回保留 nullReason 的完整结果。
     *
     * <p>默认实现退化为 {@link #compute}（丢失 reason，统一标 INSUFFICIENT_BARS）；
     * 子类（如 {@code AbstractBarSeriesFactor}）覆写以提供精确 reason。
     */
    default FactorOutcome computeOutcome(Instant asOf, I input, Map<String, Object> hints) {
        FactorValue v = compute(asOf, input, hints);
        if (v.isNull()) {
            return FactorOutcome.nullWith(FactorOutcome.NullReason.INSUFFICIENT_BARS);
        }
        return FactorOutcome.of(v.value());
    }
}
