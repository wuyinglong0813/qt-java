package com.quantumtrade.risk.infrastructure;

import com.quantumtrade.risk.domain.OrderGatewayPort;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 实盘下单 fail-fast 校验。
 *
 * <p>启动期校验规则：
 * <ul>
 *   <li>{@code trading.live-order.enabled=false}（默认）：不做任何额外校验，注入 {@link MockOrderGateway}</li>
 *   <li>{@code trading.live-order.enabled=true}：
 *     <ul>
 *       <li>必须配置 {@code trading.live-order.approved-by}，否则启动失败</li>
 *       <li>必须配置 {@code trading.live-order.broker-key-ref} 指向 KMS / Vault，否则启动失败</li>
 *       <li>不允许默认 {@link MockOrderGateway}（必须显式提供真实 Bean，P0 阶段无实现，启动失败）</li>
 *     </ul>
 *   </li>
 * </ul>
 */
@Configuration
public class LiveTradingGuard {

    private static final Logger log = LoggerFactory.getLogger(LiveTradingGuard.class);

    @Bean
    public OrderGatewayPort orderGatewayPort() {
        // P0 阶段默认 mock，MVP 阶段如接券商需替换为真实实现
        return new MockOrderGateway();
    }

    @Bean
    public CommandLineRunner liveTradingFailFastChecker(LiveTradingProperties properties,
                                                        OrderGatewayPort gateway) {
        return args -> validate(properties, gateway);
    }

    /**
     * 校验逻辑提取为静态方法便于单测直接调用。
     */
    public static void validate(LiveTradingProperties properties, OrderGatewayPort gateway) {
        if (!properties.isEnabled()) {
            log.info("[live-order-guard] 实盘下单接口默认关闭（trading.live-order.enabled=false），合规安全态");
            return;
        }

        // 强校验：开启实盘必须有审批人 + 券商密钥引用
        if (isBlank(properties.getApprovedBy())) {
            throw new IllegalStateException(
                    "[live-order-guard] FAIL-FAST: trading.live-order.enabled=true 但 approved-by 未配置；"
                            + "实盘开关变更必须显式提供合规审批人，否则不允许启动。");
        }
        if (isBlank(properties.getBrokerKeyRef())) {
            throw new IllegalStateException(
                    "[live-order-guard] FAIL-FAST: trading.live-order.enabled=true 但 broker-key-ref 未配置；"
                            + "必须提供 KMS / Vault 中的密钥引用（绝不允许直接配置密钥），否则不允许启动。");
        }
        if (gateway instanceof MockOrderGateway) {
            throw new IllegalStateException(
                    "[live-order-guard] FAIL-FAST: trading.live-order.enabled=true 但仍使用 MockOrderGateway；"
                            + "请提供对接券商的真实 OrderGatewayPort 实现并替换默认 Bean，否则不允许启动。");
        }
        log.warn("[live-order-guard] 实盘下单接口已启用 approvedBy={} brokerKeyRef={} gateway={}",
                properties.getApprovedBy(),
                properties.getBrokerKeyRef(),
                gateway.getClass().getSimpleName());
    }

    private static boolean isBlank(String s) {
        return s == null || s.isBlank();
    }
}
