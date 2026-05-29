package com.quantumtrade.factor.web.dto;

import jakarta.validation.constraints.NotBlank;
import java.util.List;

/**
 * 前端创建/更新因子的请求体。
 * 必填字段与 factor.schema.json 对齐；部分字段提供默认值。
 */
public class FactorCreateRequest {

    @NotBlank
    private String id;
    @NotBlank
    private String version = "1.0.0";
    @NotBlank
    private String category = "price_volume";
    @NotBlank
    private String description;
    private String owner = "frontend";
    private String status = "draft";
    @NotBlank
    private String window = "1d";
    private String refreshFreq = "daily";
    private String computeCost = "low";
    private boolean pitSafe = true;
    private String nullPolicy = "drop";
    @NotBlank
    private String economicLogic;
    private String expression;
    private List<String> tags = List.of();
    /** 数据源列表，默认 market.daily_bar */
    private List<String> dataSources = List.of("market.daily_bar");
    /** 依赖字段列表 */
    private List<String> fields = List.of("close");

    public String getId() { return id; }
    public void setId(String id) { this.id = id; }
    public String getVersion() { return version; }
    public void setVersion(String version) { this.version = version; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getDescription() { return description; }
    public void setDescription(String description) { this.description = description; }
    public String getOwner() { return owner; }
    public void setOwner(String owner) { this.owner = owner; }
    public String getStatus() { return status; }
    public void setStatus(String status) { this.status = status; }
    public String getWindow() { return window; }
    public void setWindow(String window) { this.window = window; }
    public String getRefreshFreq() { return refreshFreq; }
    public void setRefreshFreq(String refreshFreq) { this.refreshFreq = refreshFreq; }
    public String getComputeCost() { return computeCost; }
    public void setComputeCost(String computeCost) { this.computeCost = computeCost; }
    public boolean isPitSafe() { return pitSafe; }
    public void setPitSafe(boolean pitSafe) { this.pitSafe = pitSafe; }
    public String getNullPolicy() { return nullPolicy; }
    public void setNullPolicy(String nullPolicy) { this.nullPolicy = nullPolicy; }
    public String getEconomicLogic() { return economicLogic; }
    public void setEconomicLogic(String economicLogic) { this.economicLogic = economicLogic; }
    public String getExpression() { return expression; }
    public void setExpression(String expression) { this.expression = expression; }
    public List<String> getTags() { return tags; }
    public void setTags(List<String> tags) { this.tags = tags; }
    public List<String> getDataSources() { return dataSources; }
    public void setDataSources(List<String> dataSources) { this.dataSources = dataSources; }
    public List<String> getFields() { return fields; }
    public void setFields(List<String> fields) { this.fields = fields; }
}
