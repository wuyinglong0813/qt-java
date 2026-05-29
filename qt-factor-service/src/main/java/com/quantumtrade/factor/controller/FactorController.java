package com.quantumtrade.factor.controller;

import com.quantumtrade.factor.adapter.clickhouse.FactorValueQueryRepository;
import com.quantumtrade.factor.application.FactorBatchStats;
import com.quantumtrade.factor.application.FactorComputeService;
import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.FactorComputer;
import com.quantumtrade.factor.domain.FactorMetadata;
import com.quantumtrade.factor.domain.FactorOutcome;
import com.quantumtrade.factor.domain.FactorRegistry;
import com.quantumtrade.factor.domain.MarketBarLoader;
import com.quantumtrade.factor.infrastructure.FactorCatalogLoader;
import com.quantumtrade.factor.infrastructure.FactorComputerRegistry;
import com.quantumtrade.factor.web.dto.ComputeRequest;
import com.quantumtrade.factor.web.dto.ComputeResponse;
import com.quantumtrade.factor.web.dto.FactorCreateRequest;
import com.quantumtrade.factor.web.dto.FactorPreviewDto;
import com.quantumtrade.factor.web.dto.FactorValueDto;
import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.infra.response.ApiResponse;
import com.quantumtrade.infra.trace.TraceIdHolder;
import jakarta.validation.Valid;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.yaml.snakeyaml.DumperOptions;
import org.yaml.snakeyaml.Yaml;

/**
 * 因子目录查询 + 计算 + 预览接口。
 *
 * <p>Controller 保持薄：参数承接 / 响应转换 / 调用 service。业务在 service。
 */
@RestController
@RequestMapping("/factors")
public class FactorController {

    private static final Logger log = LoggerFactory.getLogger(FactorController.class);
    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");
    private static final int PREVIEW_LOOKBACK = 60;

    private final FactorRegistry registry;
    private final FactorComputerRegistry computers;
    private final FactorComputeService computeService;
    private final MarketBarLoader loader;
    private final FactorValueQueryRepository valueQuery;

    private final Path catalogDir;

    public FactorController(FactorRegistry registry,
                            FactorComputerRegistry computers,
                            FactorComputeService computeService,
                            MarketBarLoader loader,
                            FactorValueQueryRepository valueQuery,
                            @Value("${quantumtrade.factor-catalog.dir:}") String catalogDirStr) {
        this.registry = Objects.requireNonNull(registry);
        this.computers = Objects.requireNonNull(computers);
        this.computeService = Objects.requireNonNull(computeService);
        this.loader = Objects.requireNonNull(loader);
        this.valueQuery = Objects.requireNonNull(valueQuery);
        this.catalogDir = FactorCatalogLoader.resolveDefaultCatalogDir(catalogDirStr);
    }

    // ============ 目录查询 ============

    @GetMapping
    public ApiResponse<List<FactorMetadata>> list(
            @RequestParam(value = "status", required = false) String status,
            @RequestParam(value = "category", required = false) String category) {
        List<FactorMetadata> items = registry.findAll().stream()
                .filter(m -> status == null || status.equalsIgnoreCase(m.status()))
                .filter(m -> category == null || category.equalsIgnoreCase(m.category()))
                .toList();
        return ApiResponse.success(items);
    }

    @GetMapping("/{id}/{version}")
    public ApiResponse<FactorMetadata> detail(
            @PathVariable("id") String id,
            @PathVariable("version") String version) {
        return registry.find(id, version)
                .map(ApiResponse::success)
                .orElseGet(() -> ApiResponse.failure(
                        ErrorCode.FACTOR_NOT_REGISTERED,
                        "因子未注册：" + id + "@" + version));
    }

    /**
     * 因子值矩阵查询（ClickHouse 已落库数据，供前端因子值 list 页）。
     */
    @GetMapping("/values")
    public ApiResponse<List<FactorValueDto>> listValues(
            @RequestParam("asOf") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf,
            @RequestParam(value = "symbol", required = false) String symbol,
            @RequestParam(value = "factorId", required = false) String factorId) {
        return ApiResponse.success(valueQuery.list(asOf, symbol, factorId));
    }

    // ============ 因子计算 ============

    /**
     * 触发批量因子计算并落 ClickHouse {@code qt.factor_value}。
     */
    @PostMapping("/compute")
    public ComputeResponse compute(@Valid @RequestBody ComputeRequest req) {
        String trace = Objects.toString(TraceIdHolder.get(), "");
        log.info("compute request asOf={} symbols={} factors={} trace={}",
                req.asOf(),
                req.symbols() == null ? "default" : req.symbols().size(),
                req.factorIds() == null ? "all" : req.factorIds().size(),
                trace);
        FactorBatchStats stats = computeService.compute(req.asOf(), req.symbols(), req.factorIds());
        return ComputeResponse.from(trace, stats);
    }

    // ============ 单股因子预览 ============

    /**
     * 单股因子值预览（不落库，纯计算 + 返回）。
     */
    @GetMapping("/preview")
    public FactorPreviewDto preview(
            @RequestParam("symbol") String symbol,
            @RequestParam("asOf") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate asOf) {
        String trace = Objects.toString(TraceIdHolder.get(), "");
        BarSeries series = loader.load(symbol, asOf, PREVIEW_LOOKBACK);
        Instant asOfInstant = asOf.atTime(15, 0).atZone(SHANGHAI).toInstant();

        Map<String, FactorPreviewDto.FactorPoint> result = new LinkedHashMap<>();
        for (FactorComputer<BarSeries> fc : computers.findAll()) {
            FactorOutcome outcome;
            try {
                outcome = fc.computeOutcome(asOfInstant, series, Map.of());
            } catch (RuntimeException ex) {
                log.warn("preview compute failed symbol={} factor={} err={}",
                        symbol, fc.metadata().id(), ex.toString());
                outcome = FactorOutcome.nullWith(FactorOutcome.NullReason.UNKNOWN);
            }
            String factorId = fc.metadata().id();
            if (outcome.isNull()) {
                result.put(factorId, new FactorPreviewDto.FactorPoint(null,
                        outcome.nullReason().name()));
            } else {
                result.put(factorId, new FactorPreviewDto.FactorPoint(
                        outcome.value().toPlainString(), null));
            }
        }
        return new FactorPreviewDto(trace, symbol, asOf.toString(), result,
                "本数据仅供研究使用，不构成投资建议。");
    }

    // ============ 因子 CRUD（前端因子池管理） ============

    @PostMapping
    public ApiResponse<FactorMetadata> create(@Valid @RequestBody FactorCreateRequest req) {
        String key = req.getId() + "@" + req.getVersion();
        Path file = catalogDir.resolve(req.getId() + ".yaml");
        if (Files.exists(file)) {
            return ApiResponse.failure(ErrorCode.SYS_PARAM_INVALID,
                    "因子文件已存在：" + file.getFileName());
        }

        Map<String, Object> yamlMap = toYamlMap(req);
        writeYamlFile(file, yamlMap);
        log.info("factor created via API: {} file={}", key, file.getFileName());

        return registry.find(req.getId(), req.getVersion())
                .map(ApiResponse::success)
                .orElseGet(() -> ApiResponse.success(null)); // Watcher 将异步注册
    }

    @PutMapping("/{id}/{version}")
    public ApiResponse<FactorMetadata> update(
            @PathVariable("id") String id,
            @PathVariable("version") String version,
            @Valid @RequestBody FactorCreateRequest req) {
        Path file = catalogDir.resolve(id + ".yaml");
        if (!Files.exists(file)) {
            return ApiResponse.failure(ErrorCode.FACTOR_NOT_REGISTERED,
                    "因子文件不存在：" + file.getFileName());
        }

        Map<String, Object> yamlMap = toYamlMap(req);
        writeYamlFile(file, yamlMap);
        log.info("factor updated via API: {}@{} file={}", id, version, file.getFileName());

        return registry.find(id, version)
                .map(ApiResponse::success)
                .orElseGet(() -> ApiResponse.success(null));
    }

    @DeleteMapping("/{id}/{version}")
    public ApiResponse<String> delete(
            @PathVariable("id") String id,
            @PathVariable("version") String version) {
        Path file = catalogDir.resolve(id + ".yaml");
        if (!Files.exists(file)) {
            return ApiResponse.failure(ErrorCode.FACTOR_NOT_REGISTERED,
                    "因子文件不存在：" + file.getFileName());
        }
        try {
            Files.delete(file);
            log.info("factor deleted via API: {}@{} file={}", id, version, file.getFileName());
        } catch (IOException e) {
            return ApiResponse.failure(ErrorCode.SYS_INTERNAL_ERROR,
                    "删除因子文件失败：" + e.getMessage());
        }
        return ApiResponse.success("因子 " + id + "@" + version + " 已删除（Watcher 将异步注销）");
    }

    // ---- helpers ----

    private static Map<String, Object> toYamlMap(FactorCreateRequest req) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put("id", req.getId());
        m.put("version", req.getVersion());
        m.put("category", req.getCategory());
        m.put("description", req.getDescription());
        m.put("owner", req.getOwner());
        m.put("status", req.getStatus());
        m.put("window", req.getWindow());
        m.put("refresh_freq", req.getRefreshFreq());
        m.put("compute_cost", req.getComputeCost());
        m.put("pit_safe", req.isPitSafe());
        m.put("null_policy", req.getNullPolicy());
        m.put("economic_logic", req.getEconomicLogic());
        if (req.getExpression() != null && !req.getExpression().isBlank()) {
            m.put("expression", req.getExpression());
        }
        m.put("tags", req.getTags() != null ? req.getTags() : List.of());

        Map<String, Object> inputs = new LinkedHashMap<>();
        inputs.put("data_sources", req.getDataSources() != null ? req.getDataSources() : List.of("market.daily_bar"));
        inputs.put("fields", req.getFields() != null ? req.getFields() : List.of("close"));
        m.put("inputs", inputs);

        String today = LocalDate.now().toString();
        m.put("created_at", today);
        m.put("updated_at", today);
        return m;
    }

    private static void writeYamlFile(Path file, Map<String, Object> data) {
        DumperOptions opts = new DumperOptions();
        opts.setDefaultFlowStyle(DumperOptions.FlowStyle.BLOCK);
        opts.setPrettyFlow(true);
        Yaml yaml = new Yaml(opts);
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, yaml.dump(data));
        } catch (IOException e) {
            throw new RuntimeException("写入因子 YAML 失败：" + file, e);
        }
    }
}
