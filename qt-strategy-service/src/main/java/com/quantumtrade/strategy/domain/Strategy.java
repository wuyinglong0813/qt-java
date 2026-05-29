package com.quantumtrade.strategy.domain;

import java.time.Instant;
import java.util.List;

/**
 * 策略 SPI（策略模式）。
 *
 * <p>实现规约：
 * <ul>
 *   <li>纯函数语义：相同输入 + 相同 {@code asOf} 必须输出相同结果</li>
 *   <li>禁止读取 {@code asOf} 之后的数据（PIT 一致）</li>
 *   <li>禁止使用「推荐 / 买入 / 卖出」等指令性词汇，统一为「候选 / 关注 / 风险提示」</li>
 *   <li>异常透传，不要吞异常；超时控制由编排层负责</li>
 * </ul>
 *
 * <p>常见类型（用注解 / 元数据标识，运行时按需启用）：
 * <ul>
 *   <li>候选生成 (Generator)</li>
 *   <li>过滤 (Filter)：涨跌停 / 停牌 / ST / 黑名单 / 新股次新股</li>
 *   <li>排序 (Ranker)：按概率 / 综合分排序</li>
 *   <li>解释聚合 (Explainer)：填充 reasons / riskNotes</li>
 * </ul>
 */
public interface Strategy {

    /** 策略稳定 id（蛇形命名）。 */
    String id();

    /** 语义化版本，breaking 变更必须升 major。 */
    String version();

    /**
     * 对候选列表执行本策略，返回新列表。
     *
     * @param asOf  PIT 时间，禁止读取此时间之后的数据
     * @param input 上游候选（可为空 List）
     */
    List<Candidate> apply(Instant asOf, List<Candidate> input);
}
