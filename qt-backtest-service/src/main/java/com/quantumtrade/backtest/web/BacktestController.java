package com.quantumtrade.backtest.web;

import com.quantumtrade.backtest.application.BacktestEngine;
import com.quantumtrade.backtest.application.BacktestEngine.BacktestOutput;
import com.quantumtrade.backtest.application.MetricsCalculator.Metrics;
import com.quantumtrade.backtest.domain.BacktestRun;
import com.quantumtrade.backtest.domain.BacktestRun.Status;
import com.quantumtrade.backtest.domain.DailyPosition;
import com.quantumtrade.backtest.domain.EquityPoint;
import com.quantumtrade.backtest.web.dto.BacktestResponse;
import com.quantumtrade.backtest.web.dto.RunBacktestRequest;
import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.infra.response.ApiResponse;
import jakarta.validation.Valid;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/backtest")
public class BacktestController {

    private static final Logger log = LoggerFactory.getLogger(BacktestController.class);

    private final BacktestEngine engine;
    private final ConcurrentHashMap<String, BacktestRun> runs = new ConcurrentHashMap<>();
    private final ConcurrentHashMap<String, BacktestOutput> outputs = new ConcurrentHashMap<>();

    public BacktestController(BacktestEngine engine) {
        this.engine = engine;
    }

    @PostMapping("/run")
    public ApiResponse<BacktestResponse> run(@Valid @RequestBody RunBacktestRequest req) {
        BacktestRun run = BacktestRun.create(
                req.getName() != null ? req.getName() : "backtest-" + req.getStartDate(),
                req.getFactorIds(), req.getStartDate(), req.getEndDate());
        runs.put(run.id(), run);

        // 同步执行（简单实现；后续可改异步 + 状态轮询）
        try {
            BacktestRun running = run.withStatus(Status.RUNNING);
            runs.put(run.id(), running);

            BacktestOutput output = engine.execute(running);
            outputs.put(run.id(), output);

            BacktestRun completed = running.withStatus(Status.COMPLETED);
            runs.put(run.id(), completed);

            BacktestResponse resp = BacktestResponse.from(completed);
            fillMetrics(resp, output);
            return ApiResponse.success(resp);
        } catch (Exception e) {
            log.error("backtest failed: id={} err={}", run.id(), e.toString());
            BacktestRun failed = run.withError(e.getMessage());
            runs.put(run.id(), failed);
            return ApiResponse.failure(ErrorCode.SYS_INTERNAL_ERROR, "回测失败: " + e.getMessage());
        }
    }

    @GetMapping
    public ApiResponse<List<BacktestResponse>> list() {
        List<BacktestResponse> result = new ArrayList<>();
        for (BacktestRun run : runs.values()) {
            BacktestResponse resp = BacktestResponse.from(run);
            BacktestOutput out = outputs.get(run.id());
            if (out != null) fillMetrics(resp, out);
            result.add(resp);
        }
        result.sort((a, b) -> b.getCreatedAt().compareTo(a.getCreatedAt()));
        return ApiResponse.success(result);
    }

    @GetMapping("/{id}")
    public ApiResponse<BacktestResponse> detail(@PathVariable("id") String id) {
        BacktestRun run = runs.get(id);
        if (run == null) {
            return ApiResponse.failure(ErrorCode.SYS_RESOURCE_NOT_FOUND, "回测不存在: " + id);
        }
        BacktestResponse resp = BacktestResponse.from(run);
        BacktestOutput out = outputs.get(id);
        if (out != null) fillMetrics(resp, out);
        return ApiResponse.success(resp);
    }

    @GetMapping("/{id}/equity")
    public ApiResponse<List<EquityPoint>> equity(@PathVariable("id") String id) {
        BacktestOutput out = outputs.get(id);
        if (out == null) {
            return ApiResponse.failure(ErrorCode.SYS_RESOURCE_NOT_FOUND, "回测结果不存在: " + id);
        }
        return ApiResponse.success(out.equityCurve());
    }

    private static void fillMetrics(BacktestResponse resp, BacktestOutput out) {
        Metrics m = out.metrics();
        resp.setTotalReturn(m.totalReturn());
        resp.setAnnualReturn(m.annualReturn());
        resp.setSharpeRatio(m.sharpeRatio());
        resp.setMaxDrawdown(m.maxDrawdown());
        resp.setWinRate(m.winRate());
        resp.setProfitLossRatio(m.profitLossRatio());
        resp.setIcPearson(m.icPearson());
        resp.setPositionCount(out.positions().size());
        resp.setTradingDays(out.equityCurve().size());
    }
}
