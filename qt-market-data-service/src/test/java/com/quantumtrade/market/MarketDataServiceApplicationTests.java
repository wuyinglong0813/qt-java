package com.quantumtrade.market;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Clock;
import java.time.LocalDate;

import com.quantumtrade.infra.time.TradingCalendarService;
import com.quantumtrade.infra.web.TraceIdFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 启动 sanity check：上下文加载成功，infra-common 的核心 Bean（Clock / TradingCalendarService / TraceIdFilter）
 * 全部通过自动装配就绪，业务模块无需重复扫包。
 */
@SpringBootTest
class MarketDataServiceApplicationTests {

    @Autowired Clock clock;
    @Autowired TradingCalendarService calendarService;
    @Autowired TraceIdFilter traceIdFilter;

    @Test
    void contextLoadsAndInfraBeansArePresent() {
        assertThat(clock).isNotNull();
        assertThat(calendarService).isNotNull();
        assertThat(calendarService.isTradingDay(LocalDate.of(2025, 1, 2))).isTrue();
        assertThat(calendarService.isTradingDay(LocalDate.of(2025, 1, 29))).isFalse();
        assertThat(traceIdFilter).isNotNull();
    }
}
