package com.quantumtrade.infra.errors;

import java.util.Objects;

/**
 * QuantumTrade 异常基类。
 *
 * <p>三个子类按语义划分：
 * <ul>
 *   <li>{@link BizException}：业务规则违反，调用方应处理且不重试</li>
 *   <li>{@link SysException}：系统级故障，调用方按 {@link ErrorCode#retryable()} 决定是否重试</li>
 *   <li>{@link ExternalException}：外部依赖故障，包装下游异常</li>
 * </ul>
 */
public abstract class QuantumTradeException extends RuntimeException {

    private final ErrorCode errorCode;

    protected QuantumTradeException(ErrorCode errorCode) {
        this(errorCode, errorCode.defaultMessage(), null);
    }

    protected QuantumTradeException(ErrorCode errorCode, String detail) {
        this(errorCode, detail, null);
    }

    protected QuantumTradeException(ErrorCode errorCode, String detail, Throwable cause) {
        super(buildMessage(errorCode, detail), cause);
        this.errorCode = Objects.requireNonNull(errorCode, "errorCode 不能为 null");
    }

    public ErrorCode errorCode() {
        return errorCode;
    }

    private static String buildMessage(ErrorCode code, String detail) {
        if (detail == null || detail.isBlank()) {
            return code.code() + ": " + code.defaultMessage();
        }
        return code.code() + ": " + detail;
    }
}
