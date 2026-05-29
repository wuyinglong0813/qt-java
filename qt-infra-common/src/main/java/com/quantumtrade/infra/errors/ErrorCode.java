package com.quantumtrade.infra.errors;

/**
 * 全局错误码枚举。
 *
 * <p>语义与 {@code contracts/errors/error-codes.yaml} 保持一致。
 *
 * <p>演进规则：
 * <ul>
 *   <li>只追加，不删除、不重命名</li>
 *   <li>废弃的错误码用 {@code @Deprecated} 标记，保留至少 1 个版本周期</li>
 *   <li>{@link #code()} 是字符串而非序数，DB / 消息 / 日志统一存字符串</li>
 * </ul>
 */
public enum ErrorCode {

    SUCCESS("SUCCESS", 200, Level.INFO, false, "操作成功"),

    // ---- 系统级 ----
    SYS_INTERNAL_ERROR("SYS_INTERNAL_ERROR", 500, Level.ERROR, false, "系统内部错误"),
    SYS_TIMEOUT("SYS_TIMEOUT", 504, Level.ERROR, true, "请求超时"),
    SYS_RATE_LIMITED("SYS_RATE_LIMITED", 429, Level.WARN, true, "请求频率超限"),
    SYS_PARAM_INVALID("SYS_PARAM_INVALID", 400, Level.WARN, false, "参数校验失败"),
    SYS_UNAUTHORIZED("SYS_UNAUTHORIZED", 401, Level.WARN, false, "未授权"),
    SYS_FORBIDDEN("SYS_FORBIDDEN", 403, Level.WARN, false, "无权限"),
    SYS_RESOURCE_NOT_FOUND("SYS_RESOURCE_NOT_FOUND", 404, Level.WARN, false, "资源不存在"),

    // ---- 行情 ----
    MARKET_SYMBOL_NOT_FOUND("MARKET_SYMBOL_NOT_FOUND", 404, Level.WARN, false, "标的代码不存在"),
    MARKET_BAR_GAP_DETECTED("MARKET_BAR_GAP_DETECTED", 200, Level.WARN, false, "检测到行情缺口，已记录数据质量事件"),

    // ---- 因子 ----
    FACTOR_NOT_REGISTERED("FACTOR_NOT_REGISTERED", 400, Level.ERROR, false, "因子未注册"),
    FACTOR_VERSION_MISMATCH("FACTOR_VERSION_MISMATCH", 400, Level.ERROR, false, "因子版本不匹配"),
    FACTOR_PIT_VIOLATION("FACTOR_PIT_VIOLATION", 500, Level.FATAL, false, "因子计算违反 PIT 约束，已阻断"),

    // ---- 模型 ----
    MODEL_UNAVAILABLE("MODEL_UNAVAILABLE", 503, Level.ERROR, true, "模型服务不可用，已触发规则兜底"),
    MODEL_OUTPUT_SCHEMA_INVALID("MODEL_OUTPUT_SCHEMA_INVALID", 500, Level.ERROR, false, "模型输出 schema 校验失败"),

    // ---- 策略与信号 ----
    STRATEGY_NOT_FOUND("STRATEGY_NOT_FOUND", 404, Level.WARN, false, "策略不存在"),
    SIGNAL_BLOCKED_BY_RISK("SIGNAL_BLOCKED_BY_RISK", 200, Level.INFO, false, "信号被风控拦截"),

    // ---- 风控 ----
    RISK_BLACKLIST_HIT("RISK_BLACKLIST_HIT", 200, Level.WARN, false, "标的命中黑名单"),
    RISK_LIMIT_EXCEEDED("RISK_LIMIT_EXCEEDED", 200, Level.WARN, false, "超出风控限额"),
    RISK_CIRCUIT_BREAKER_OPEN("RISK_CIRCUIT_BREAKER_OPEN", 503, Level.ERROR, false, "风控熔断已打开"),
    RISK_LIVE_ORDER_DISABLED("RISK_LIVE_ORDER_DISABLED", 403, Level.WARN, false, "实盘下单接口已关闭（默认安全态）"),
    RISK_COMPLIANCE_WORDING("RISK_COMPLIANCE_WORDING", 400, Level.ERROR, false,
            "输出文案包含违规词汇（推荐 / 买入 / 卖出 等指令性词）"),

    // ---- LLM ----
    LLM_JSON_SCHEMA_INVALID("LLM_JSON_SCHEMA_INVALID", 502, Level.ERROR, true, "LLM 输出 JSON 校验失败"),
    LLM_PROVIDER_UNAVAILABLE("LLM_PROVIDER_UNAVAILABLE", 503, Level.ERROR, true, "LLM 提供商不可用"),

    // ---- 外部数据源 ----
    EXT_AKSHARE_ERROR("EXT_AKSHARE_ERROR", 502, Level.ERROR, true, "AKShare 数据源调用失败");

    public enum Level { INFO, WARN, ERROR, FATAL }

    private final String code;
    private final int httpStatus;
    private final Level level;
    private final boolean retryable;
    private final String defaultMessage;

    ErrorCode(String code, int httpStatus, Level level, boolean retryable, String defaultMessage) {
        this.code = code;
        this.httpStatus = httpStatus;
        this.level = level;
        this.retryable = retryable;
        this.defaultMessage = defaultMessage;
    }

    public String code() { return code; }
    public int httpStatus() { return httpStatus; }
    public Level level() { return level; }
    public boolean retryable() { return retryable; }
    public String defaultMessage() { return defaultMessage; }
}
