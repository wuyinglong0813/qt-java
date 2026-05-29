package com.quantumtrade.intel.web;

import com.quantumtrade.intel.adapter.clickhouse.IntelEventRepository;
import com.quantumtrade.intel.application.IntelIngestService;
import com.quantumtrade.intel.application.IntelIngestService.IngestStats;
import com.quantumtrade.intel.domain.IntelEvent;
import com.quantumtrade.intel.web.dto.IntelEventResponse;
import com.quantumtrade.infra.response.ApiResponse;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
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
@RequestMapping("/intel")
public class IntelController {

    private static final Logger log = LoggerFactory.getLogger(IntelController.class);
    private final IntelEventRepository repo;
    private final IntelIngestService service;

    public IntelController(IntelEventRepository repo, IntelIngestService service) {
        this.repo = repo;
        this.service = service;
    }

    /** 查询情报事件 */
    @GetMapping("/news")
    public ApiResponse<List<IntelEventResponse>> list(
            @RequestParam("symbol") String symbol,
            @RequestParam(value = "date", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        LocalDate d = date != null ? date : LocalDate.now();
        List<IntelEvent> events = repo.queryBySymbol(symbol, d);
        List<IntelEventResponse> resp = events.stream().map(IntelEventResponse::from).toList();
        return ApiResponse.success(resp);
    }

    /** 手动触发采集 */
    @PostMapping("/ingest")
    public ApiResponse<Map<String, Object>> ingest() {
        log.info("manual intel ingest triggered");
        IngestStats stats = service.ingest();
        return ApiResponse.success(Map.of(
                "symbols", stats.symbols(),
                "events", stats.events(),
                "elapsedMs", stats.elapsedMs()
        ));
    }
}
