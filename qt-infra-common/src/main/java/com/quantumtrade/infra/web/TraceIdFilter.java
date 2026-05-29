package com.quantumtrade.infra.web;

import java.io.IOException;

import com.quantumtrade.infra.trace.TraceIdHolder;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * HTTP 入口 traceId 过滤器（Servlet 栈）。
 *
 * <p>行为：
 * <ol>
 *   <li>读取请求头 {@link TraceIdHolder#HTTP_HEADER}，缺省时自动生成新 traceId</li>
 *   <li>写入 MDC，全链路日志自动带 traceId</li>
 *   <li>回写响应头，便于前端透传到下一跳</li>
 *   <li>请求结束清理 MDC，避免线程复用泄漏</li>
 * </ol>
 *
 * <p>注册：由 {@code InfraWebAutoConfiguration} 自动注入，无需在业务模块重复声明。
 */
@Order(Ordered.HIGHEST_PRECEDENCE)
public class TraceIdFilter extends OncePerRequestFilter {

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String headerVal = request.getHeader(TraceIdHolder.HTTP_HEADER);
        String traceId = TraceIdHolder.setOrGenerate(headerVal);
        try {
            response.setHeader(TraceIdHolder.HTTP_HEADER, traceId);
            chain.doFilter(request, response);
        } finally {
            TraceIdHolder.clear();
        }
    }
}
