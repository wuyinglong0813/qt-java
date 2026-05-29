package com.quantumtrade.factor.application;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/**
 * 一次 {@code POST /factor/compute} 的执行统计。
 *
 * @param asOf            PIT 基准日
 * @param symbolsCount    实际计算的标的数
 * @param factorsCount    实际计算的因子数
 * @param totalAttempted  尝试计算的总次数 = symbols × factors
 * @param computed        有有效因子值的次数
 * @param nulledByReason  null 计数（按原因聚合）
 * @param errors          意外异常计数（应该 0；非 0 时检查日志）
 * @param insertedRows    实际写入 ClickHouse 的行数（含 null 行）
 * @param elapsedMs       端到端耗时
 * @param sampleNullSymbols 抽样 null 的 symbol（最多 5 个，便于排查）
 */
public record FactorBatchStats(
        LocalDate asOf,
        int symbolsCount,
        int factorsCount,
        int totalAttempted,
        int computed,
        Map<String, Integer> nulledByReason,
        int errors,
        int insertedRows,
        long elapsedMs,
        List<String> sampleNullSymbols
) {
}
