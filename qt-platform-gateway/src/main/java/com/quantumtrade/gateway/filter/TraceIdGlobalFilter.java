package com.quantumtrade.gateway.filter;

import com.quantumtrade.infra.trace.TraceIdHolder;
import org.slf4j.MDC;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.HttpHeaders;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

/**
 * 网关全局 traceId 过滤器（webflux 栈）。
 *
 * <p>行为：
 * <ol>
 *   <li>从上游请求头读取 traceId，缺省则生成新的</li>
 *   <li>注入到 MDC（用于日志） + 下游请求头（用于跨服务透传） + 响应头（用于前端透传到下一跳）</li>
 *   <li>响应结束后清理 MDC</li>
 * </ol>
 *
 * <p>注意：webflux 是 reactive 栈，MDC 不能跨线程自动传播。复杂场景需要 Reactor Context + Hooks
 * （MVP 阶段引入 micrometer-tracing 统一）。P0 仅做请求线程内的 MDC 注入。
 */
@Component
public class TraceIdGlobalFilter implements GlobalFilter, Ordered {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest originalRequest = exchange.getRequest();
        HttpHeaders headers = originalRequest.getHeaders();
        String headerVal = headers.getFirst(TraceIdHolder.HTTP_HEADER);
        String traceId = (headerVal == null || headerVal.isBlank()) ? TraceIdHolder.generate() : headerVal;

        // 注入下游请求头
        ServerHttpRequest mutated = originalRequest.mutate()
                .header(TraceIdHolder.HTTP_HEADER, traceId)
                .build();
        ServerHttpResponse response = exchange.getResponse();
        response.getHeaders().set(TraceIdHolder.HTTP_HEADER, traceId);

        MDC.put(TraceIdHolder.MDC_KEY, traceId);
        return chain.filter(exchange.mutate().request(mutated).build())
                .doFinally(sig -> MDC.remove(TraceIdHolder.MDC_KEY));
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }
}
