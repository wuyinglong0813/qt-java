package com.quantumtrade.strategy.web;

import com.quantumtrade.infra.response.ApiResponse;
import com.quantumtrade.infra.trace.TraceIdHolder;
import com.quantumtrade.strategy.application.SignalGenerateService;
import com.quantumtrade.strategy.application.SignalQueryService;
import com.quantumtrade.strategy.web.dto.GenerateResponse;
import com.quantumtrade.strategy.web.dto.SignalDetailDto;
import com.quantumtrade.strategy.web.dto.SignalPageDto;
import java.time.LocalDate;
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
@RequestMapping("/signals")
public class SignalController {

    private static final Logger log = LoggerFactory.getLogger(SignalController.class);

    private final SignalQueryService query;
    private final SignalGenerateService generate;

    public SignalController(SignalQueryService query, SignalGenerateService generate) {
        this.query = Objects.requireNonNull(query);
        this.generate = Objects.requireNonNull(generate);
    }

    @GetMapping
    public ApiResponse<SignalPageDto> list(
            @RequestParam(value = "asOfDate", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOfDate,
            @RequestParam(value = "pageNo", defaultValue = "1") int pageNo,
            @RequestParam(value = "pageSize", defaultValue = "20") int pageSize) {
        return ApiResponse.success(query.list(asOfDate, pageNo, pageSize));
    }

    @GetMapping("/{signalId}")
    public ApiResponse<SignalDetailDto> detail(@PathVariable("signalId") String signalId) {
        return ApiResponse.success(query.getDetail(signalId));
    }

    @PostMapping("/generate")
    public GenerateResponse generate(
            @RequestParam(value = "asOf", required = false)
            @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        String trace = Objects.toString(TraceIdHolder.get(), "");
        LocalDate tradeDate = asOf != null ? asOf : LocalDate.now();
        log.info("signal generate request asOf={} trace={}", tradeDate, trace);
        SignalGenerateService.GenerateStats stats = generate.generate(tradeDate);
        return GenerateResponse.from(trace, stats);
    }
}
