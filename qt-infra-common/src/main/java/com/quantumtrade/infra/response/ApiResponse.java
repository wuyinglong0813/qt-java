package com.quantumtrade.infra.response;

import java.time.Instant;
import java.util.Objects;

import com.quantumtrade.infra.compliance.DisclaimerConstants;
import com.quantumtrade.infra.errors.ErrorCode;
import com.quantumtrade.infra.time.ClockHolder;
import com.quantumtrade.infra.trace.TraceIdHolder;

/**
 * 统一 REST 响应封装。与 {@code contracts/openapi/*.yaml} 的 ApiResponse 对齐。
 *
 * <p>红线：
 * <ul>
 *   <li>{@link #disclaimer} 字段非空（构造时强制校验）</li>
 *   <li>{@link #traceId} 字段非空，从 MDC 自动取，没有则生成</li>
 * </ul>
 */
public final class ApiResponse<T> {

    private final String traceId;
    private final String code;
    private final String message;
    private final String disclaimer;
    private final Instant serverTime;
    private final T data;

    private ApiResponse(String traceId, String code, String message, String disclaimer, Instant serverTime, T data) {
        this.traceId = Objects.requireNonNull(traceId, "traceId 不能为 null");
        this.code = Objects.requireNonNull(code, "code 不能为 null");
        this.message = Objects.requireNonNull(message, "message 不能为 null");
        if (disclaimer == null || disclaimer.isBlank()) {
            throw new IllegalArgumentException("disclaimer 必须非空");
        }
        this.disclaimer = disclaimer;
        this.serverTime = Objects.requireNonNull(serverTime, "serverTime 不能为 null");
        this.data = data;
    }

    public static <T> ApiResponse<T> success(T data) {
        return new ApiResponse<>(
                resolveTraceId(),
                ErrorCode.SUCCESS.code(),
                ErrorCode.SUCCESS.defaultMessage(),
                DisclaimerConstants.DEFAULT_DISCLAIMER,
                ClockHolder.now(),
                data);
    }

    public static <T> ApiResponse<T> success(T data, String disclaimer) {
        return new ApiResponse<>(
                resolveTraceId(),
                ErrorCode.SUCCESS.code(),
                ErrorCode.SUCCESS.defaultMessage(),
                disclaimer,
                ClockHolder.now(),
                data);
    }

    public static <T> ApiResponse<T> failure(ErrorCode errorCode) {
        return failure(errorCode, errorCode.defaultMessage());
    }

    public static <T> ApiResponse<T> failure(ErrorCode errorCode, String message) {
        return new ApiResponse<>(
                resolveTraceId(),
                errorCode.code(),
                message,
                DisclaimerConstants.DEFAULT_DISCLAIMER,
                ClockHolder.now(),
                null);
    }

    private static String resolveTraceId() {
        String existing = TraceIdHolder.get();
        return existing != null ? existing : TraceIdHolder.setOrGenerate(null);
    }

    // ---- accessors ----
    public String getTraceId() { return traceId; }
    public String getCode() { return code; }
    public String getMessage() { return message; }
    public String getDisclaimer() { return disclaimer; }
    public Instant getServerTime() { return serverTime; }
    public T getData() { return data; }
}
