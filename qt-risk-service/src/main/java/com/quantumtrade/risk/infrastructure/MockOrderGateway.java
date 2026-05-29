package com.quantumtrade.risk.infrastructure;

import com.quantumtrade.infra.errors.BizException;
import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.risk.domain.OrderGatewayPort;
import com.quantumtrade.risk.domain.OrderRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * 实盘下单网关的 P0 默认实现：任何 submit 调用都直接抛 RISK_LIVE_ORDER_DISABLED。
 *
 * <p>{@link #healthy()} 始终返回 false，便于调用方判断「未配置实盘网关」。
 *
 * <p>这是合规默认安全态：避免任何配置错误导致意外下单。
 */
public class MockOrderGateway implements OrderGatewayPort {

    private static final Logger log = LoggerFactory.getLogger(MockOrderGateway.class);

    @Override
    public String submit(OrderRequest request) {
        log.warn("[mock-order-gateway] 实盘下单接口已关闭，请求被拒：clientOrderId={} symbol={} side={}",
                request.clientOrderId(), request.symbol(), request.side());
        throw new BizException(ErrorCode.RISK_LIVE_ORDER_DISABLED,
                "MockOrderGateway: 实盘下单接口默认关闭，clientOrderId=" + request.clientOrderId());
    }

    @Override
    public boolean healthy() {
        return false;
    }
}
