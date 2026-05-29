package com.quantumtrade.factor.infrastructure;

import com.quantumtrade.factor.domain.BarSeries;
import com.quantumtrade.factor.domain.FactorComputer;
import com.quantumtrade.factor.domain.FactorMetadata;
import com.quantumtrade.factor.domain.FactorRegistry;
import jakarta.annotation.PostConstruct;
import java.util.Collection;
import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * FactorComputer 注册中心：Spring 启动期收集所有 {@code FactorComputer<BarSeries>} bean
 * 并按 {@code id@version} 建立索引。支持运行时动态注册/注销（热加载）。
 *
 * <p>启动期对齐校验：
 * <ul>
 *   <li>每个 Computer 必须对应一个 catalog YAML（key 一致）</li>
 *   <li>每个 status=draft 且非 "blocked"（描述中含此标记）的 YAML 应该有 Computer 实现；缺失只 warn 不 fail</li>
 * </ul>
 *
 * <p>线程安全：使用 ConcurrentHashMap，支持运行时读写。
 */
@Component
public class FactorComputerRegistry {

    private static final Logger log = LoggerFactory.getLogger(FactorComputerRegistry.class);
    /** description 中包含此标记的 YAML 视为本阶段未实现，校验时跳过缺失警告。 */
    private static final String BLOCKED_MARKER = "[阶段 B 暂不实现";

    private final List<FactorComputer<BarSeries>> allComputers;
    private final FactorRegistry catalogRegistry;
    private final Map<String, FactorComputer<BarSeries>> byKey = new ConcurrentHashMap<>();
    /** 通过表达式注册的 key，index() 校验时跳过（它们不由 Spring bean 提供）。 */
    private final Set<String> expressionKeys = ConcurrentHashMap.newKeySet();

    public FactorComputerRegistry(List<FactorComputer<BarSeries>> allComputers,
                                  FactorRegistry catalogRegistry) {
        this.allComputers = allComputers;
        this.catalogRegistry = catalogRegistry;
    }

    @PostConstruct
    void index() {
        for (FactorComputer<BarSeries> c : allComputers) {
            FactorMetadata m = c.metadata();
            String key = m.key();
            if (byKey.containsKey(key)) {
                throw new IllegalStateException("FactorComputer 重复注册: " + key
                        + " (class=" + c.getClass().getName() + ")");
            }
            byKey.put(key, c);
            log.info("registered factor computer: {} ({})", key, c.getClass().getSimpleName());
        }

        // 反向校验：catalog 中的 factor 是否都有实现（blocked 的和表达式注册的跳过）
        Collection<FactorMetadata> allCatalog = catalogRegistry.findAll();
        for (FactorMetadata m : allCatalog) {
            if (m.description() != null && m.description().contains(BLOCKED_MARKER)) {
                continue;
            }
            if (!byKey.containsKey(m.key()) && !expressionKeys.contains(m.key())) {
                log.warn("catalog factor missing computer implementation: {}", m.key());
            }
        }
        log.info("FactorComputerRegistry indexed: computers={} catalog={} expressionKeys={}",
                byKey.size(), allCatalog.size(), expressionKeys.size());
    }

    /**
     * 动态注册 FactorComputer（热加载/表达式因子）。
     * 如果 key 已存在则抛出 IllegalStateException。
     */
    public void register(FactorComputer<BarSeries> computer) {
        String key = computer.metadata().key();
        FactorComputer<BarSeries> old = byKey.putIfAbsent(key, computer);
        if (old != null) {
            throw new IllegalStateException("FactorComputer already registered: " + key);
        }
        log.info("dynamically registered factor computer: {} ({})", key,
                computer.getClass().getSimpleName());
    }

    /**
     * 动态注册 FactorComputer 标记为表达式类型（index() 反向校验时跳过）。
     */
    public void registerExpression(FactorComputer<BarSeries> computer) {
        String key = computer.metadata().key();
        expressionKeys.add(key);
        register(computer);
    }

    /**
     * 注销 FactorComputer。
     * @return 如果之前已注册则返回 true
     */
    public boolean unregister(String key) {
        expressionKeys.remove(key);
        FactorComputer<BarSeries> removed = byKey.remove(key);
        if (removed != null) {
            log.info("dynamically unregistered factor computer: {}", key);
        }
        return removed != null;
    }

    /**
     * 注册或替换 FactorComputer（用于热加载修改）。
     */
    public void registerOrReplace(FactorComputer<BarSeries> computer) {
        String key = computer.metadata().key();
        byKey.put(key, computer);
        log.info("registered/replaced factor computer: {} ({})", key,
                computer.getClass().getSimpleName());
    }

    /**
     * 检查 key 是否已注册。
     */
    public boolean containsKey(String key) {
        return byKey.containsKey(key);
    }

    public Optional<FactorComputer<BarSeries>> find(String id, String version) {
        return Optional.ofNullable(byKey.get(id + "@" + version));
    }

    public Collection<FactorComputer<BarSeries>> findAll() {
        return Collections.unmodifiableCollection(byKey.values());
    }

    public int size() {
        return byKey.size();
    }
}
