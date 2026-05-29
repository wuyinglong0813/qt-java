package com.quantumtrade.bff.web;

import com.fasterxml.jackson.databind.JsonNode;
import com.quantumtrade.bff.application.BffService;
import com.quantumtrade.bff.config.BffProperties;
import com.quantumtrade.infra.response.ApiResponse;
import java.util.Map;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * BFF API：聚合多服务为一站式仪表盘接口。
 */
@RestController
@RequestMapping("/bff")
public class BffController {

    private final BffService bff;
    private final BffProperties props;

    public BffController(BffService bff, BffProperties props) {
        this.bff = bff;
        this.props = props;
    }

    /** 仪表盘聚合：信号 + 因子目录 + 最近回测 */
    @GetMapping("/dashboard")
    public ApiResponse<Map<String, Object>> dashboard(
            @RequestParam(value = "asOf", required = false) String asOf) {
        String dateParam = asOf != null ? asOf : java.time.LocalDate.now().toString();

        JsonNode signals = bff.fetch("signals:" + dateParam,
                props.getServices().getSignal() + "/signals?asOfDate=" + dateParam + "&pageNo=1&pageSize=5");

        JsonNode factors = bff.fetch("factors",
                props.getServices().getFactor() + "/factors");

        JsonNode backtests = bff.fetch("backtests",
                props.getServices().getBacktest() + "/backtest");

        return ApiResponse.success(Map.of(
                "signals", signals != null ? signals : "unavailable",
                "factors", factors != null ? factors : "unavailable",
                "backtests", backtests != null ? backtests : "unavailable"
        ));
    }

    /** 透传信号接口 */
    @GetMapping("/signals")
    public JsonNode signals(
            @RequestParam(value = "asOfDate", required = false) String asOfDate,
            @RequestParam(value = "pageNo", defaultValue = "1") int pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        String cacheKey = "signals:" + asOfDate + ":" + pageNo;
        String url = props.getServices().getSignal() + "/signals?asOfDate="
                + (asOfDate != null ? asOfDate : "") + "&pageNo=" + pageNo + "&pageSize=" + pageSize;
        return bff.fetch(cacheKey, url);
    }
}
