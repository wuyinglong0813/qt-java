package com.quantumtrade.factor.domain;

import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * 因子注册中心：内存索引，按 {@code id@version} 唯一定位。
 *
 * <p>线程安全：使用 ConcurrentHashMap，支持运行时动态注册/注销（热加载）。
 */
public class FactorRegistry {

    private final Map<String, FactorMetadata> byKey = new ConcurrentHashMap<>();

    public void register(FactorMetadata metadata) {
        String key = metadata.key();
        FactorMetadata old = byKey.putIfAbsent(key, metadata);
        if (old != null) {
            throw new IllegalStateException("因子已存在：" + key + "（不允许重复注册）");
        }
    }

    /** 注销因子元数据。返回 true 表示之前已注册。 */
    public boolean unregister(String key) {
        FactorMetadata removed = byKey.remove(key);
        return removed != null;
    }

    /** 注册或替换因子元数据（用于热加载修改）。 */
    public void registerOrReplace(FactorMetadata metadata) {
        byKey.put(metadata.key(), metadata);
    }

    public Optional<FactorMetadata> find(String id, String version) {
        return Optional.ofNullable(byKey.get(id + "@" + version));
    }

    public Collection<FactorMetadata> findAll() {
        return Collections.unmodifiableCollection(byKey.values());
    }

    public Map<String, Long> countByStatus() {
        Map<String, Long> result = new HashMap<>();
        for (FactorMetadata m : byKey.values()) {
            result.merge(m.status(), 1L, Long::sum);
        }
        return result;
    }

    public int size() {
        return byKey.size();
    }
}
