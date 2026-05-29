package com.quantumtrade.factor.infrastructure;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import com.quantumtrade.factor.domain.FactorMetadata;
import com.quantumtrade.factor.domain.FactorRegistry;
import com.quantumtrade.factor.expression.ExprLexer;
import com.quantumtrade.factor.expression.ExprNode;
import com.quantumtrade.factor.expression.ExprParseException;
import com.quantumtrade.factor.expression.ExprParser;
import com.quantumtrade.factor.expression.Token;
import com.quantumtrade.factor.impl.ExpressionFactorComputer;
import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.infra.errors.SysException;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.AbstractConstruct;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.ScalarNode;
import org.yaml.snakeyaml.nodes.Tag;

/**
 * 启动期加载 factor-catalog 目录下的所有 YAML 到 {@link FactorRegistry}。
 *
 * <p>解析规则：
 * <ul>
 *   <li>YAML 时间戳禁用默认 java.util.Date 解析，保持字符串后用 {@link LocalDate#parse(CharSequence)}</li>
 *   <li>任一文件 schema 不合规直接 fail-fast；启动失败优于带病运行</li>
 *   <li>忽略以 {@code _} 或 {@code .} 开头的文件（保留 README / 模板等）</li>
 * </ul>
 *
 * <p>路径优先级：构造参数 > 环境变量 {@code QT_FACTOR_CATALOG_DIR} > 默认 {@code ../factor-catalog/factors}。
 */
public class FactorCatalogLoader {

    private static final Logger log = LoggerFactory.getLogger(FactorCatalogLoader.class);

    private final Path catalogDir;

    public FactorCatalogLoader(Path catalogDir) {
        this.catalogDir = catalogDir;
    }

    public void loadInto(FactorRegistry registry) {
        if (!Files.exists(catalogDir) || !Files.isDirectory(catalogDir)) {
            throw new SysException(ErrorCode.SYS_INTERNAL_ERROR,
                    "factor-catalog 目录不存在或非目录：" + catalogDir.toAbsolutePath());
        }

        List<Path> files = collectYamlFiles(catalogDir);
        log.info("[factor-catalog] 扫描到 {} 个 YAML 文件，路径={}", files.size(), catalogDir.toAbsolutePath());

        int registered = 0;
        for (Path file : files) {
            FactorMetadata metadata = parse(file);
            registry.register(metadata);
            registered++;
        }
        log.info("[factor-catalog] 注册完成：共 {} 个因子，按状态分布 {}",
                registered, registry.countByStatus());
    }

    /**
     * 为所有包含 expression 字段的因子创建 ExpressionFactorComputer 并注册。
     */
    public void loadExpressionComputers(FactorRegistry registry, FactorComputerRegistry computerRegistry) {
        List<Path> files = collectYamlFiles(catalogDir);
        int count = 0;
        for (Path file : files) {
            Map<String, Object> root = parseYaml(file);
            String exprStr = (String) root.get("expression");
            if (exprStr == null || exprStr.isBlank()) {
                continue;
            }
            String id = require(root, "id", file);
            String version = require(root, "version", file);
            String key = id + "@" + version;
            if (computerRegistry.containsKey(key)) {
                continue; // 已注册（如 @Component 实现优先）
            }
            ExprNode expr = parseExpression(exprStr, file);
            FactorMetadata metadata = registry.find(id, version)
                    .orElseThrow(() -> new SysException(ErrorCode.SYS_INTERNAL_ERROR,
                            "表达因子未在 registry 中找到：" + key));
            ExpressionFactorComputer computer = new ExpressionFactorComputer(metadata, expr);
            computerRegistry.registerExpression(computer);
            count++;
        }
        log.info("[factor-catalog] 加载了 {} 个表达式因子", count);
    }

    /**
     * 解析单个 YAML 文件为 FactorMetadata（供 Watcher 热加载使用）。
     */
    public FactorMetadata parseSingle(Path file) {
        return parse(file);
    }

    /**
     * 解析表达字符串为 AST。失败抛 SysException。
     */
    public static ExprNode parseExpression(String exprStr, Path file) {
        try {
            List<Token> tokens = ExprLexer.tokenize(exprStr);
            return new ExprParser(tokens).parse();
        } catch (ExprParseException e) {
            throw new SysException(ErrorCode.SYS_INTERNAL_ERROR,
                    "因子表达式解析失败：" + file + " expression=" + exprStr + " 原因=" + e.getMessage(), e);
        }
    }

    /**
     * 解析 YAML 返回原始 Map（供 Watcher 等需要 raw 数据的场景）。
     */
    @SuppressWarnings("unchecked")
    public Map<String, Object> parseYaml(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            Yaml yaml = newYaml();
            Map<String, Object> root = yaml.load(in);
            if (root == null) {
                throw new SysException(ErrorCode.SYS_INTERNAL_ERROR, "因子 YAML 为空：" + file);
            }
            return root;
        } catch (IOException e) {
            throw new SysException(ErrorCode.SYS_INTERNAL_ERROR, "读取因子 YAML 失败：" + file, e);
        }
    }

    private static List<Path> collectYamlFiles(Path dir) {
        try (Stream<Path> stream = Files.walk(dir)) {
            return stream
                    .filter(Files::isRegularFile)
                    .filter(p -> {
                        String name = p.getFileName().toString();
                        return (name.endsWith(".yaml") || name.endsWith(".yml"))
                                && !name.startsWith("_")
                                && !name.startsWith(".");
                    })
                    .sorted()
                    .toList();
        } catch (IOException e) {
            throw new SysException(ErrorCode.SYS_INTERNAL_ERROR,
                    "遍历 factor-catalog 目录失败：" + dir, e);
        }
    }

    @SuppressWarnings("unchecked")
    private FactorMetadata parse(Path file) {
        try (InputStream in = Files.newInputStream(file)) {
            Yaml yaml = newYaml();
            Map<String, Object> root = yaml.load(in);
            if (root == null) {
                throw new SysException(ErrorCode.SYS_INTERNAL_ERROR,
                        "因子 YAML 为空：" + file);
            }
            try {
                return new FactorMetadata(
                        require(root, "id", file),
                        require(root, "version", file),
                        require(root, "category", file),
                        require(root, "description", file),
                        require(root, "owner", file),
                        require(root, "status", file),
                        require(root, "window", file),
                        require(root, "refresh_freq", file),
                        require(root, "compute_cost", file),
                        Boolean.TRUE.equals(root.get("pit_safe")),
                        require(root, "null_policy", file),
                        require(root, "economic_logic", file),
                        (List<String>) root.getOrDefault("tags", List.of()),
                        parseDate(root.get("created_at"), "created_at", file),
                        parseDate(root.get("updated_at"), "updated_at", file),
                        root);
            } catch (IllegalArgumentException | NullPointerException e) {
                throw new SysException(ErrorCode.SYS_INTERNAL_ERROR,
                        "因子 YAML schema 不合规：" + file + " 原因：" + e.getMessage(), e);
            }
        } catch (IOException e) {
            throw new SysException(ErrorCode.SYS_INTERNAL_ERROR,
                    "读取因子 YAML 失败：" + file, e);
        }
    }

    private static String require(Map<String, Object> root, String key, Path file) {
        Object v = root.get(key);
        if (v == null || v.toString().isBlank()) {
            throw new IllegalArgumentException("缺失字段 " + key + " in " + file);
        }
        return v.toString();
    }

    private static LocalDate parseDate(Object value, String field, Path file) {
        if (value == null) {
            throw new IllegalArgumentException("缺失字段 " + field + " in " + file);
        }
        if (value instanceof LocalDate ld) {
            return ld;
        }
        if (value instanceof CharSequence cs) {
            return LocalDate.parse(cs.toString());
        }
        throw new IllegalArgumentException("字段 " + field + " 无法解析：" + value.getClass() + " in " + file);
    }

    /** 禁用 timestamp 自动转 java.util.Date，保持字符串。 */
    private static Yaml newYaml() {
        LoaderOptions options = new LoaderOptions();
        SafeConstructor constructor = new SafeConstructor(options) {
            {
                yamlConstructors.put(Tag.TIMESTAMP, new AbstractConstruct() {
                    @Override
                    public Object construct(Node node) {
                        return ((ScalarNode) node).getValue();
                    }
                });
            }
        };
        return new Yaml(constructor);
    }

    public static Path resolveDefaultCatalogDir(String configured) {
        // 1. 显式配置优先
        if (configured != null && !configured.isBlank()) {
            return Path.of(configured);
        }
        // 2. 环境变量
        String env = System.getenv("QT_FACTOR_CATALOG_DIR");
        if (env != null && !env.isBlank()) {
            return Path.of(env);
        }
        // 3. 默认：相对工作目录的 ../factor-catalog/factors（适配 IDE/mvn 启动时的 module 根工作目录）
        Path cwd = Path.of("").toAbsolutePath();
        // 先尝试 cwd/../factor-catalog/factors
        Path candidate = cwd.getParent() == null ? null : cwd.getParent().resolve("factor-catalog/factors");
        if (candidate != null && Files.exists(candidate)) {
            return candidate;
        }
        // 再尝试 cwd/factor-catalog/factors（reactor 根启动）
        return cwd.resolve("factor-catalog/factors");
    }
}
