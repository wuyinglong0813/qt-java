package com.quantumtrade.infra.time;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.context.annotation.Bean;

/**
 * {@link TradingCalendarService} 自动装配。
 *
 * <p>业务模块仅需依赖 infra-common，无需手动声明 Bean 与扫包路径。
 *
 * <p>可通过配置 {@code quantumtrade.trading-calendar.location} 覆盖默认日历文件位置。
 */
@AutoConfiguration
public class TradingCalendarAutoConfiguration {

    @Bean
    @ConditionalOnMissingBean
    public TradingCalendarService tradingCalendarService(
            @Value("${quantumtrade.trading-calendar.location:classpath:calendar/cn-trading-calendar.yaml}")
                    String resourceLocation) {
        return new TradingCalendarService(resourceLocation);
    }
}
