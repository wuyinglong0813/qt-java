package com.quantumtrade.infra.errors;

/**
 * 业务异常：业务规则违反，调用方应处理，且默认不重试。
 *
 * <p>典型场景：参数不合法、资源不存在、策略未找到、风控拦截等。
 */
public class BizException extends QuantumTradeException {

    public BizException(ErrorCode errorCode) {
        super(errorCode);
    }

    public BizException(ErrorCode errorCode, String detail) {
        super(errorCode, detail);
    }

    public BizException(ErrorCode errorCode, String detail, Throwable cause) {
        super(errorCode, detail, cause);
    }
}
