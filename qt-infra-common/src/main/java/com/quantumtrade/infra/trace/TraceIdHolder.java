package com.quantumtrade.infra.trace;

import java.util.UUID;
import java.util.concurrent.Callable;

import org.slf4j.MDC;

/**
 * traceId 持有与跨线程传递工具。
 *
 * <p>规约：所有关键链路日志必须打 traceId；跨语言（Java ↔ Python ↔ 前端）必须贯穿。
 *
 * <p>使用：
 * <ul>
 *   <li>HTTP / gRPC 入口：在过滤器中调用 {@link #setOrGenerate(String)} 写入 MDC</li>
 *   <li>跨线程：用 {@link #wrap(Runnable)} / {@link #wrap(Callable)} 包装异步任务</li>
 *   <li>请求结束：必须 {@link #clear()}（推荐放在 finally 块）</li>
 * </ul>
 */
public final class TraceIdHolder {

    public static final String MDC_KEY = "traceId";
    public static final String HTTP_HEADER = "X-Trace-Id";

    private TraceIdHolder() {}

    /** 写入 traceId；为空时自动生成。 */
    public static String setOrGenerate(String traceId) {
        String id = (traceId == null || traceId.isBlank()) ? generate() : traceId;
        MDC.put(MDC_KEY, id);
        return id;
    }

    public static String get() {
        return MDC.get(MDC_KEY);
    }

    public static void clear() {
        MDC.remove(MDC_KEY);
    }

    public static String generate() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    /** 包装 Runnable 以在新线程中保留 traceId。 */
    public static Runnable wrap(Runnable task) {
        final String current = MDC.get(MDC_KEY);
        return () -> {
            String previous = MDC.get(MDC_KEY);
            try {
                if (current != null) {
                    MDC.put(MDC_KEY, current);
                }
                task.run();
            } finally {
                if (previous != null) {
                    MDC.put(MDC_KEY, previous);
                } else {
                    MDC.remove(MDC_KEY);
                }
            }
        };
    }

    /** 包装 Callable 以在新线程中保留 traceId。 */
    public static <T> Callable<T> wrap(Callable<T> task) {
        final String current = MDC.get(MDC_KEY);
        return () -> {
            String previous = MDC.get(MDC_KEY);
            try {
                if (current != null) {
                    MDC.put(MDC_KEY, current);
                }
                return task.call();
            } finally {
                if (previous != null) {
                    MDC.put(MDC_KEY, previous);
                } else {
                    MDC.remove(MDC_KEY);
                }
            }
        };
    }
}
