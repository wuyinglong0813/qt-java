package com.quantumtrade.infra.errors;

/**
 * 外部依赖异常：包装第三方服务故障（AKShare / Tushare / LLM Provider / 券商 OpenAPI 等）。
 *
 * <p>典型场景：HTTP 5xx、超时、限流、配额耗尽、协议字段缺失等。
 */
public class ExternalException extends QuantumTradeException {

    private final String provider;

    public ExternalException(ErrorCode errorCode, String provider) {
        super(errorCode);
        this.provider = provider;
    }

    public ExternalException(ErrorCode errorCode, String provider, String detail) {
        super(errorCode, detail);
        this.provider = provider;
    }

    public ExternalException(ErrorCode errorCode, String provider, String detail, Throwable cause) {
        super(errorCode, detail, cause);
        this.provider = provider;
    }

    public String provider() {
        return provider;
    }
}
