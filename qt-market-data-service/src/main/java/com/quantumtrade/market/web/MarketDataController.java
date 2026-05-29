package com.quantumtrade.market.web;

import com.quantumtrade.infra.errors.BizException;
import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.infra.response.ApiResponse;
import com.quantumtrade.infra.trace.TraceIdHolder;
import com.quantumtrade.market.application.BarIngestService;
import com.quantumtrade.market.application.MarketBarQueryService;
import com.quantumtrade.market.web.dto.BackfillResponse;
import com.quantumtrade.market.web.dto.IngestResponse;
import com.quantumtrade.market.web.dto.MarketBarDto;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/market")
public class MarketDataController {

    private static final Logger log = LoggerFactory.getLogger(MarketDataController.class);
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final BarIngestService ingest;
    private final MarketBarQueryService query;
    private final Clock clock;

    public MarketDataController(BarIngestService ingest, MarketBarQueryService query, Clock clock) {
        this.ingest = Objects.requireNonNull(ingest);
        this.query = Objects.requireNonNull(query);
        this.clock = Objects.requireNonNull(clock);
    }

    /**
     * 指定交易日的日 K 列表（供前端行情 list 页）。
     */
    @GetMapping("/bars")
    public ApiResponse<List<MarketBarDto>> listBars(
            @RequestParam(value = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate tradeDate = (date != null) ? date : LocalDate.now(clock.withZone(SHANGHAI));
        return ApiResponse.success(query.listByTradeDate(tradeDate));
    }

    /**
     * 单只标的历史日 K（供前端行情 detail 页）。
     */
    @GetMapping("/bars/{symbol}")
    public ApiResponse<List<MarketBarDto>> barHistory(
            @PathVariable("symbol") String symbol,
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        if (from.isAfter(to)) {
            throw new BizException(ErrorCode.SYS_PARAM_INVALID, "from > to");
        }
        return ApiResponse.success(query.history(symbol, from, to));
    }

    /**
     * 触发指定交易日的沪深 300 行情接入。
     *
     * @param date 交易日，缺省取当前日期（Asia/Shanghai）
     */
    @PostMapping("/ingest")
    public IngestResponse ingest(
            @RequestParam(value = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate tradeDate = (date != null) ? date : LocalDate.now(clock.withZone(SHANGHAI));
        String trace = Objects.toString(TraceIdHolder.get(), "");
        log.info("ingest request tradeDate={} trace={}", tradeDate, trace);
        BarIngestService.IngestStats stats = ingest.ingestDailyHs300(tradeDate);
        return IngestResponse.from(trace, stats);
    }

    /**
     * 历史回填：阶段 B 因子计算的前置步骤。
     *
     * <p>fixture 模式下产出可复现的伪随机历史；真实接口模式下仅当日真实，其余日期等价当日。
     */
    @PostMapping("/backfill")
    public BackfillResponse backfill(
            @RequestParam("from") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam("to") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        String trace = Objects.toString(TraceIdHolder.get(), "");
        log.info("backfill request from={} to={} trace={}", from, to, trace);
        BarIngestService.BackfillStats stats = ingest.backfillRange(from, to);
        return BackfillResponse.from(trace, stats);
    }
}
