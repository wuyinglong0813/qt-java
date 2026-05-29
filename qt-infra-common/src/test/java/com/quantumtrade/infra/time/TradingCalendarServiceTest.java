package com.quantumtrade.infra.time;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class TradingCalendarServiceTest {

    private TradingCalendarService service;

    @BeforeEach
    void setUp() {
        service = new TradingCalendarService("classpath:calendar/cn-trading-calendar.yaml");
    }

    @Test
    @DisplayName("周末非交易日")
    void weekendIsNotTradingDay() {
        // 2025-01-04 是周六
        assertThat(service.isTradingDay(LocalDate.of(2025, 1, 4))).isFalse();
        // 2025-01-05 是周日
        assertThat(service.isTradingDay(LocalDate.of(2025, 1, 5))).isFalse();
    }

    @Test
    @DisplayName("法定节假日非交易日（春节、国庆等）")
    void holidayIsNotTradingDay() {
        // 2025 春节
        assertThat(service.isTradingDay(LocalDate.of(2025, 1, 29))).isFalse();
        // 2025 国庆
        assertThat(service.isTradingDay(LocalDate.of(2025, 10, 1))).isFalse();
    }

    @Test
    @DisplayName("普通工作日是交易日")
    void weekdayIsTradingDay() {
        // 2025-01-02 周四
        assertThat(service.isTradingDay(LocalDate.of(2025, 1, 2))).isTrue();
        // 2026-03-12 周四
        assertThat(service.isTradingDay(LocalDate.of(2026, 3, 12))).isTrue();
    }

    @Test
    @DisplayName("上一个交易日：跨周末/跨节假日")
    void previousTradingDay() {
        // 2025-01-06 周一，前一个交易日是 2025-01-03 周五
        assertThat(service.previousTradingDay(LocalDate.of(2025, 1, 6)))
                .isEqualTo(LocalDate.of(2025, 1, 3));
        // 2025-02-05 春节后第一个交易日，前一个交易日是 2025-01-27
        assertThat(service.previousTradingDay(LocalDate.of(2025, 2, 5)))
                .isEqualTo(LocalDate.of(2025, 1, 27));
    }

    @Test
    @DisplayName("下一个交易日：跨周末/跨节假日")
    void nextTradingDay() {
        // 2025-01-03 周五，下一个交易日是 2025-01-06 周一
        assertThat(service.nextTradingDay(LocalDate.of(2025, 1, 3)))
                .isEqualTo(LocalDate.of(2025, 1, 6));
    }

    @Test
    @DisplayName("区间交易日：跨多周")
    void tradingDaysBetween() {
        List<LocalDate> days = service.tradingDaysBetween(
                LocalDate.of(2025, 1, 2),
                LocalDate.of(2025, 1, 10));
        // 1/2 1/3 1/6 1/7 1/8 1/9 1/10 共 7 天（周末 1/4 1/5 不算）
        assertThat(days).hasSize(7);
        assertThat(days).startsWith(LocalDate.of(2025, 1, 2));
        assertThat(days).endsWith(LocalDate.of(2025, 1, 10));
    }

    @Test
    @DisplayName("盘中判断：交易日 09:30-11:30 与 13:00-15:00 为盘中")
    void inTradingSession() {
        ZoneId tz = ClockProvider.ASIA_SHANGHAI;
        // 2025-03-13 周四
        ZonedDateTime morningOpen = ZonedDateTime.of(2025, 3, 13, 9, 30, 0, 0, tz);
        ZonedDateTime morningClose = ZonedDateTime.of(2025, 3, 13, 11, 30, 0, 0, tz);
        ZonedDateTime lunchBreak = ZonedDateTime.of(2025, 3, 13, 12, 0, 0, 0, tz);
        ZonedDateTime afternoonOpen = ZonedDateTime.of(2025, 3, 13, 13, 0, 0, 0, tz);
        ZonedDateTime afterClose = ZonedDateTime.of(2025, 3, 13, 15, 30, 0, 0, tz);

        assertThat(service.isInTradingSession(morningOpen)).isTrue();
        assertThat(service.isInTradingSession(morningClose)).isTrue();
        assertThat(service.isInTradingSession(lunchBreak)).isFalse();
        assertThat(service.isInTradingSession(afternoonOpen)).isTrue();
        assertThat(service.isInTradingSession(afterClose)).isFalse();
    }

    @Test
    @DisplayName("非交易日任意时刻都不在盘中")
    void notInSessionOnNonTradingDay() {
        ZoneId tz = ClockProvider.ASIA_SHANGHAI;
        // 2025-10-01 国庆
        ZonedDateTime t = ZonedDateTime.of(2025, 10, 1, 10, 0, 0, 0, tz);
        assertThat(service.isInTradingSession(t)).isFalse();
    }

    @Test
    @DisplayName("日历加载统计：至少包含 2024-2026 节假日")
    void statsContainsAllYears() {
        assertThat(service.stats().get("holidays")).isGreaterThan(40);
    }
}
