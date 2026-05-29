package com.quantumtrade.risk.infrastructure;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * 实盘下单合规相关配置。
 *
 * <p>启动期由 {@code LiveTradingGuard} 强校验：
 * <ul>
 *   <li>{@code enabled=false}：放过，默认安全态</li>
 *   <li>{@code enabled=true}：必须同时提供 {@code approvedBy} + {@code brokerKeyRef}，否则 fail-fast</li>
 * </ul>
 */
@ConfigurationProperties(prefix = "trading.live-order")
public class LiveTradingProperties {

    /** 是否启用实盘下单。默认 false。 */
    private boolean enabled = false;

    /** 合规审批人（建议格式：姓名 + 工号 + 日期）。 */
    private String approvedBy = "";

    /** 券商密钥引用（指向 KMS / Vault 的 key id，绝不允许直接配置密钥本身）。 */
    private String brokerKeyRef = "";

    public boolean isEnabled() { return enabled; }
    public void setEnabled(boolean enabled) { this.enabled = enabled; }

    public String getApprovedBy() { return approvedBy; }
    public void setApprovedBy(String approvedBy) { this.approvedBy = approvedBy; }

    public String getBrokerKeyRef() { return brokerKeyRef; }
    public void setBrokerKeyRef(String brokerKeyRef) { this.brokerKeyRef = brokerKeyRef; }
}
