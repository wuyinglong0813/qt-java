package com.quantumtrade.factor.domain;

import com.fasterxml.jackson.annotation.JsonAutoDetect;
import com.fasterxml.jackson.annotation.JsonAutoDetect.Visibility;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 因子元数据（领域对象）。
 *
 * <p>对应 factor-catalog/schema/factor.schema.json，启动期由 {@code FactorCatalogLoader} 加载到内存。
 *
 * <p>不可变；扩展字段时只追加构造参数或使用 {@link #raw()} 中的原始 map。
 *
 * <p>Jackson 序列化：本类采用 record 风格的访问器（{@code id() / version() / ...}），
 * 默认 Jackson 不识别，需要 {@link JsonAutoDetect} 显式启用字段可见性。
 */
@JsonAutoDetect(fieldVisibility = Visibility.ANY, getterVisibility = Visibility.NONE,
        isGetterVisibility = Visibility.NONE, setterVisibility = Visibility.NONE)
public final class FactorMetadata {

    private final String id;
    private final String version;
    private final String category;
    private final String description;
    private final String owner;
    private final String status;
    private final String window;
    private final String refreshFreq;
    private final String computeCost;
    private final boolean pitSafe;
    private final String nullPolicy;
    private final String economicLogic;
    private final List<String> tags;
    private final LocalDate createdAt;
    private final LocalDate updatedAt;
    /** 保留原始字段映射，便于扩展字段不破坏向前兼容。 */
    private final Map<String, Object> raw;

    public FactorMetadata(String id,
                          String version,
                          String category,
                          String description,
                          String owner,
                          String status,
                          String window,
                          String refreshFreq,
                          String computeCost,
                          boolean pitSafe,
                          String nullPolicy,
                          String economicLogic,
                          List<String> tags,
                          LocalDate createdAt,
                          LocalDate updatedAt,
                          Map<String, Object> raw) {
        this.id = Objects.requireNonNull(id, "id 不能为 null");
        this.version = Objects.requireNonNull(version, "version 不能为 null");
        this.category = Objects.requireNonNull(category, "category 不能为 null");
        this.description = Objects.requireNonNull(description, "description 不能为 null");
        this.owner = Objects.requireNonNull(owner, "owner 不能为 null");
        this.status = Objects.requireNonNull(status, "status 不能为 null");
        this.window = Objects.requireNonNull(window, "window 不能为 null");
        this.refreshFreq = Objects.requireNonNull(refreshFreq, "refreshFreq 不能为 null");
        this.computeCost = Objects.requireNonNull(computeCost, "computeCost 不能为 null");
        this.pitSafe = pitSafe;
        this.nullPolicy = Objects.requireNonNull(nullPolicy, "nullPolicy 不能为 null");
        this.economicLogic = Objects.requireNonNull(economicLogic, "economicLogic 不能为 null");
        this.tags = tags == null ? List.of() : List.copyOf(tags);
        this.createdAt = Objects.requireNonNull(createdAt, "createdAt 不能为 null");
        this.updatedAt = Objects.requireNonNull(updatedAt, "updatedAt 不能为 null");
        this.raw = raw == null ? Map.of() : Map.copyOf(raw);
    }

    /** 复合主键：id + version。 */
    public String key() {
        return id + "@" + version;
    }

    public String id() { return id; }
    public String version() { return version; }
    public String category() { return category; }
    public String description() { return description; }
    public String owner() { return owner; }
    public String status() { return status; }
    public String window() { return window; }
    public String refreshFreq() { return refreshFreq; }
    public String computeCost() { return computeCost; }
    public boolean pitSafe() { return pitSafe; }
    public String nullPolicy() { return nullPolicy; }
    public String economicLogic() { return economicLogic; }
    public List<String> tags() { return tags; }
    public LocalDate createdAt() { return createdAt; }
    public LocalDate updatedAt() { return updatedAt; }
    public Map<String, Object> raw() { return raw; }

    @Override
    public String toString() {
        return "FactorMetadata{" + key() + " status=" + status + " category=" + category + "}";
    }
}
