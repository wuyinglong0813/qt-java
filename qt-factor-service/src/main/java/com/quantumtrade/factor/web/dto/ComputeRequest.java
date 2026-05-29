package com.quantumtrade.factor.web.dto;

import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.util.List;
import org.springframework.format.annotation.DateTimeFormat;

/**
 * 因子计算请求体。
 *
 * @param asOf      PIT 基准日（必填）
 * @param symbols   过滤的 symbol 列表；null/空 = 默认沪深 300 demo 30 只
 * @param factorIds 过滤的因子 ID 列表；null/空 = 全部已注册 8 个
 */
public record ComputeRequest(
        @NotNull
        @DateTimeFormat(iso = DateTimeFormat.ISO.DATE)
        LocalDate asOf,
        List<String> symbols,
        List<String> factorIds
) {
}
