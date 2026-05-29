package com.quantumtrade.infra.time;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZonedDateTime;

/**
 * 全局静态时钟门面，**仅供基础设施层使用**（如 ApiResponse 时间戳、TraceIdHolder 等无业务语义的 plumbing 代码）。
 *
 * <p>业务代码必须通过 Spring 注入 {@link Clock}，禁止使用本类（{@code ArchitectureTest} 允许 plumbing 调用）。
 *
 * <p>测试时通过 {@link #set(Clock)} 替换为 {@link Clock#fixed(Instant, java.time.ZoneId)} 控制时间。
 */
public final class ClockHolder {

    private static volatile Clock clock = Clock.system(ClockProvider.ASIA_SHANGHAI);

    private ClockHolder() {}

    public static void set(Clock newClock) {
        if (newClock == null) {
            throw new IllegalArgumentException("clock 不能为 null");
        }
        clock = newClock;
    }

    /** 仅供测试还原默认时钟。 */
    public static void resetToSystem() {
        clock = Clock.system(ClockProvider.ASIA_SHANGHAI);
    }

    public static Instant now() {
        return clock.instant();
    }

    public static ZonedDateTime nowShanghai() {
        return ZonedDateTime.ofInstant(clock.instant(), ClockProvider.ASIA_SHANGHAI);
    }

    public static LocalDate today() {
        return LocalDate.ofInstant(clock.instant(), ClockProvider.ASIA_SHANGHAI);
    }
}
