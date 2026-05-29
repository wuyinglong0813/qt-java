package com.quantumtrade.strategy.web.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.util.List;

/** 与前端 PageResult 对齐：items + meta(pageNo/pageSize/total)。 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record SignalPageDto(
        List<SignalSummaryDto> items,
        PageMetaDto meta
) {
    public record PageMetaDto(int pageNo, int pageSize, long total) {
    }
}
