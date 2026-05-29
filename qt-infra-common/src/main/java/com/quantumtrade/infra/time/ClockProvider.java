package com.quantumtrade.infra.time;

import java.time.Clock;
import java.time.ZoneId;
import java.time.ZonedDateTime;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * 全局 Clock 注入点。
 *
 * <p>红线：业务代码禁止直接调用 {@code LocalDateTime.now()} / {@code Instant.now()} /
 * {@code System.currentTimeMillis()}，必须通过注入的 {@link Clock} 获取当前时间。
 *
 * <p>该约束由 {@code ArchitectureTest} 自动校验。
 *
 * <p>时区固定 {@link #ASIA_SHANGHAI}，跨时区扩展时再支持。
 */
@AutoConfiguration
public class ClockProvider {

    public static final ZoneId ASIA_SHANGHAI = ZoneId.of("Asia/Shanghai");

    @Bean
    @ConditionalOnMissingBean
    public Clock systemClock() {
        return Clock.system(ASIA_SHANGHAI);
    }

    public static ZonedDateTime nowShanghai(Clock clock) {
        return ZonedDateTime.ofInstant(clock.instant(), ASIA_SHANGHAI);
    }
}
