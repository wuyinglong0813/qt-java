package com.quantumtrade.infra.errors;

/**
 * 系统异常：内部故障，调用方按 {@link ErrorCode#retryable()} 决定是否重试。
 *
 * <p>典型场景：数据库异常、缓存异常、配置加载失败、PIT 违反等致命错误。
 */
public class SysException extends QuantumTradeException {

    public SysException(ErrorCode errorCode) {
        super(errorCode);
    }

    public SysException(ErrorCode errorCode, String detail) {
        super(errorCode, detail);
    }

    public SysException(ErrorCode errorCode, String detail, Throwable cause) {
        super(errorCode, detail, cause);
    }
}
