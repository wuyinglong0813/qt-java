package com.quantumtrade.risk.domain;

import java.util.Objects;

import com.quantumtrade.infra.money.Money;
import com.quantumtrade.infra.money.Price;

/**
 * 下单请求（值对象，不可变）。
 *
 * <p>金额价格用 {@link Money} / {@link Price} 包装类型，禁止 double / float。
 */
public final class OrderRequest {

    public enum Side { BUY, SELL }

    public enum OrderType { LIMIT, MARKET }

    private final String accountRef;
    private final String symbol;
    private final String market;
    private final Side side;
    private final OrderType orderType;
    private final long quantity;
    private final Price limitPrice;
    private final Money estimatedAmount;
    private final String clientOrderId;
    private final String approvedBy;

    public OrderRequest(String accountRef,
                        String symbol,
                        String market,
                        Side side,
                        OrderType orderType,
                        long quantity,
                        Price limitPrice,
                        Money estimatedAmount,
                        String clientOrderId,
                        String approvedBy) {
        this.accountRef = Objects.requireNonNull(accountRef, "accountRef 不能为空");
        this.symbol = Objects.requireNonNull(symbol, "symbol 不能为空");
        this.market = Objects.requireNonNull(market, "market 不能为空");
        this.side = Objects.requireNonNull(side, "side 不能为空");
        this.orderType = Objects.requireNonNull(orderType, "orderType 不能为空");
        if (quantity <= 0) {
            throw new IllegalArgumentException("quantity 必须 > 0");
        }
        if (orderType == OrderType.LIMIT && limitPrice == null) {
            throw new IllegalArgumentException("限价单必须提供 limitPrice");
        }
        this.quantity = quantity;
        this.limitPrice = limitPrice;
        this.estimatedAmount = Objects.requireNonNull(estimatedAmount, "estimatedAmount 不能为空");
        this.clientOrderId = Objects.requireNonNull(clientOrderId, "clientOrderId 不能为空（幂等键）");
        this.approvedBy = Objects.requireNonNull(approvedBy, "approvedBy 不能为空（二次确认人）");
    }

    public String accountRef() { return accountRef; }
    public String symbol() { return symbol; }
    public String market() { return market; }
    public Side side() { return side; }
    public OrderType orderType() { return orderType; }
    public long quantity() { return quantity; }
    public Price limitPrice() { return limitPrice; }
    public Money estimatedAmount() { return estimatedAmount; }
    public String clientOrderId() { return clientOrderId; }
    public String approvedBy() { return approvedBy; }
}
