package com.quantumtrade.risk;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.quantumtrade.infra.errors.BizException;
import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.infra.money.Money;
import com.quantumtrade.infra.money.Price;
import com.quantumtrade.risk.domain.OrderGatewayPort;
import com.quantumtrade.risk.domain.OrderRequest;
import com.quantumtrade.risk.infrastructure.LiveTradingGuard;
import com.quantumtrade.risk.infrastructure.LiveTradingProperties;
import com.quantumtrade.risk.infrastructure.MockOrderGateway;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class RiskServiceApplicationTests {

    @Autowired OrderGatewayPort gateway;

    @Test
    @DisplayName("默认安全态：注入 MockOrderGateway，下单直接抛 RISK_LIVE_ORDER_DISABLED")
    void defaultGatewayRejectsAllOrders() {
        assertThat(gateway).isInstanceOf(MockOrderGateway.class);
        assertThat(gateway.healthy()).isFalse();

        OrderRequest req = sampleOrder();
        assertThatThrownBy(() -> gateway.submit(req))
                .isInstanceOf(BizException.class)
                .extracting(e -> ((BizException) e).errorCode())
                .isEqualTo(ErrorCode.RISK_LIVE_ORDER_DISABLED);
    }

    @Test
    @DisplayName("[fail-fast] enabled=true 但 approvedBy 缺失，启动期校验抛 IllegalStateException")
    void failFastWhenApprovedByMissing() {
        LiveTradingProperties props = new LiveTradingProperties();
        props.setEnabled(true);
        props.setApprovedBy("");
        props.setBrokerKeyRef("vault://broker/secret");

        assertThatThrownBy(() -> LiveTradingGuard.validate(props, new MockOrderGateway()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("approved-by 未配置");
    }

    @Test
    @DisplayName("[fail-fast] enabled=true 但 brokerKeyRef 缺失，启动期校验抛 IllegalStateException")
    void failFastWhenBrokerKeyRefMissing() {
        LiveTradingProperties props = new LiveTradingProperties();
        props.setEnabled(true);
        props.setApprovedBy("zhangsan/工号001/2026-05-25");
        props.setBrokerKeyRef("");

        assertThatThrownBy(() -> LiveTradingGuard.validate(props, new MockOrderGateway()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("broker-key-ref 未配置");
    }

    @Test
    @DisplayName("[fail-fast] enabled=true 但仍使用 MockOrderGateway，启动期校验抛 IllegalStateException")
    void failFastWhenStillUsingMock() {
        LiveTradingProperties props = new LiveTradingProperties();
        props.setEnabled(true);
        props.setApprovedBy("zhangsan/工号001/2026-05-25");
        props.setBrokerKeyRef("vault://broker/secret");

        assertThatThrownBy(() -> LiveTradingGuard.validate(props, new MockOrderGateway()))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("MockOrderGateway");
    }

    @Test
    @DisplayName("disabled 模式下校验放行")
    void disabledPassesValidation() {
        LiveTradingProperties props = new LiveTradingProperties();
        props.setEnabled(false);
        LiveTradingGuard.validate(props, new MockOrderGateway()); // 不抛即通过
    }

    private OrderRequest sampleOrder() {
        return new OrderRequest(
                "acct://demo/000001",
                "600519",
                "SH",
                OrderRequest.Side.BUY,
                OrderRequest.OrderType.LIMIT,
                100L,
                Price.of("1680.0000"),
                Money.of("168000.00"),
                "client-order-001",
                "zhangsan/工号001/2026-05-25");
    }
}
