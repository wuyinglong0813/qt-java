package com.quantumtrade.risk.domain;

/**
 * 实盘下单网关抽象端口（Hexagonal 架构的 outbound port）。
 *
 * <p>P0 默认实现：{@code MockOrderGateway}，所有调用直接抛 {@code RISK_LIVE_ORDER_DISABLED}。
 *
 * <p>MVP 阶段：接券商必须走官方 OpenAPI + 最小权限，下单接口默认关闭，开启需显式配置 + 合规审批。
 *
 * <p>红线：
 * <ul>
 *   <li>禁止存储用户证券账户密码与资金账户密钥；密钥引用统一走 {@code brokerKeyRef} 指向外部 KMS</li>
 *   <li>下单前必须经过 risk-service 的限额 / 黑白名单 / 熔断 / 合规话术校验</li>
 *   <li>所有调用强制带 traceId（由调用栈 MDC 透传）</li>
 * </ul>
 */
public interface OrderGatewayPort {

    /**
     * 提交订单。返回券商订单 id。
     *
     * @throws com.quantumtrade.infra.errors.BizException 实盘下单关闭时抛 RISK_LIVE_ORDER_DISABLED
     */
    String submit(OrderRequest request);

    /** 网关健康状态：true 表示可用，false 表示已熔断或未配置。 */
    boolean healthy();
}
