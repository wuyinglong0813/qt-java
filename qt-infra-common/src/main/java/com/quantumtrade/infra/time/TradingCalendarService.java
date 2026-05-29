package com.quantumtrade.infra.time;

import java.io.IOException;
import java.io.InputStream;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.Resource;
import org.yaml.snakeyaml.LoaderOptions;
import org.yaml.snakeyaml.Yaml;
import org.yaml.snakeyaml.constructor.AbstractConstruct;
import org.yaml.snakeyaml.constructor.SafeConstructor;
import org.yaml.snakeyaml.nodes.Node;
import org.yaml.snakeyaml.nodes.ScalarNode;
import org.yaml.snakeyaml.nodes.Tag;

/**
 * A 股交易日历服务。
 *
 * <p>能力：
 * <ul>
 *   <li>判断给定日期是否交易日（剔除周末 + 节假日 + 临时休市）</li>
 *   <li>获取上一个 / 下一个交易日</li>
 *   <li>获取区间内的交易日列表</li>
 *   <li>判断给定时刻是否在盘中（沪深：09:30-11:30 / 13:00-15:00）</li>
 *   <li>判断给定日期是否半日市（预留）</li>
 * </ul>
 *
 * <p>数据源：classpath 上的 cn-trading-calendar.yaml（P0 阶段静态文件），
 * MVP 阶段可通过 {@link #reload(Resource)} 切换到外部源。
 *
 * <p>线程安全：内部状态通过 volatile 持有不可变 snapshot，{@link #reload} 可热替换。
 */
public class TradingCalendarService {

    private static final Logger log = LoggerFactory.getLogger(TradingCalendarService.class);

    /** A 股沪深盘前 / 午盘 / 收盘时间，固定常量。 */
    public static final LocalTime MORNING_OPEN = LocalTime.of(9, 30);
    public static final LocalTime MORNING_CLOSE = LocalTime.of(11, 30);
    public static final LocalTime AFTERNOON_OPEN = LocalTime.of(13, 0);
    public static final LocalTime AFTERNOON_CLOSE = LocalTime.of(15, 0);

    private final String resourceLocation;
    private volatile CalendarSnapshot snapshot;

    public TradingCalendarService(String resourceLocation) {
        this.resourceLocation = resourceLocation;
        this.snapshot = loadFromClasspath();
    }

    /** 是否交易日。 */
    public boolean isTradingDay(LocalDate date) {
        if (date == null) {
            return false;
        }
        DayOfWeek dow = date.getDayOfWeek();
        if (dow == DayOfWeek.SATURDAY || dow == DayOfWeek.SUNDAY) {
            return false;
        }
        CalendarSnapshot s = snapshot;
        return !s.holidays.contains(date) && !s.extraClosures.contains(date);
    }

    /** 是否半日市（A 股目前无固定半日市，预留）。 */
    public boolean isHalfDay(LocalDate date) {
        return snapshot.halfDays.contains(date);
    }

    /** 获取上一个交易日（不含当前）。 */
    public LocalDate previousTradingDay(LocalDate date) {
        LocalDate d = date.minusDays(1);
        for (int i = 0; i < 30; i++) {
            if (isTradingDay(d)) {
                return d;
            }
            d = d.minusDays(1);
        }
        throw new IllegalStateException("30 天内未找到交易日，日历数据可能缺失：" + date);
    }

    /** 获取下一个交易日（不含当前）。 */
    public LocalDate nextTradingDay(LocalDate date) {
        LocalDate d = date.plusDays(1);
        for (int i = 0; i < 30; i++) {
            if (isTradingDay(d)) {
                return d;
            }
            d = d.plusDays(1);
        }
        throw new IllegalStateException("30 天内未找到交易日，日历数据可能缺失：" + date);
    }

    /** 闭区间内的交易日列表（含 from / to）。 */
    public List<LocalDate> tradingDaysBetween(LocalDate from, LocalDate to) {
        if (from == null || to == null || from.isAfter(to)) {
            return Collections.emptyList();
        }
        List<LocalDate> result = new java.util.ArrayList<>();
        LocalDate d = from;
        while (!d.isAfter(to)) {
            if (isTradingDay(d)) {
                result.add(d);
            }
            d = d.plusDays(1);
        }
        return result;
    }

    /** 给定时刻是否在盘中。半日市仅上午时段。 */
    public boolean isInTradingSession(ZonedDateTime dateTime) {
        if (dateTime == null) {
            return false;
        }
        ZonedDateTime shanghai = dateTime.withZoneSameInstant(ClockProvider.ASIA_SHANGHAI);
        LocalDate date = shanghai.toLocalDate();
        if (!isTradingDay(date)) {
            return false;
        }
        LocalTime t = shanghai.toLocalTime();
        boolean morning = !t.isBefore(MORNING_OPEN) && !t.isAfter(MORNING_CLOSE);
        if (isHalfDay(date)) {
            return morning;
        }
        boolean afternoon = !t.isBefore(AFTERNOON_OPEN) && !t.isAfter(AFTERNOON_CLOSE);
        return morning || afternoon;
    }

    /** 热加载（MVP 阶段对接外部源时使用）。 */
    public synchronized void reload(Resource resource) {
        this.snapshot = CalendarSnapshot.parse(resource);
        log.info("交易日历已热加载：holidays={} extraClosures={} halfDays={}",
                snapshot.holidays.size(), snapshot.extraClosures.size(), snapshot.halfDays.size());
    }

    private CalendarSnapshot loadFromClasspath() {
        String location = resourceLocation.startsWith("classpath:")
                ? resourceLocation.substring("classpath:".length())
                : resourceLocation;
        Resource resource = new ClassPathResource(location);
        CalendarSnapshot s = CalendarSnapshot.parse(resource);
        log.info("交易日历已加载：location={} holidays={} extraClosures={} halfDays={}",
                location, s.holidays.size(), s.extraClosures.size(), s.halfDays.size());
        return s;
    }

    /** 内部不可变 snapshot。 */
    private static final class CalendarSnapshot {
        private final Set<LocalDate> holidays;
        private final Set<LocalDate> extraClosures;
        private final Set<LocalDate> halfDays;

        private CalendarSnapshot(Set<LocalDate> holidays, Set<LocalDate> extraClosures, Set<LocalDate> halfDays) {
            this.holidays = Collections.unmodifiableSet(holidays);
            this.extraClosures = Collections.unmodifiableSet(extraClosures);
            this.halfDays = Collections.unmodifiableSet(halfDays);
        }

        @SuppressWarnings("unchecked")
        static CalendarSnapshot parse(Resource resource) {
            try (InputStream in = resource.getInputStream()) {
                Yaml yaml = newYaml();
                Map<String, Object> root = yaml.load(in);
                if (root == null) {
                    throw new IllegalStateException("交易日历文件为空：" + resource);
                }
                Set<LocalDate> holidays = extractDates((List<Map<String, Object>>) root.get("holidays"));
                Set<LocalDate> extra = extractDates((List<Map<String, Object>>) root.get("extra_closures"));
                Set<LocalDate> half = extractDates((List<Map<String, Object>>) root.get("half_days"));
                return new CalendarSnapshot(holidays, extra, half);
            } catch (IOException e) {
                throw new IllegalStateException("加载交易日历失败：" + resource, e);
            }
        }

        private static Set<LocalDate> extractDates(List<Map<String, Object>> list) {
            Set<LocalDate> result = new HashSet<>();
            if (list == null) {
                return result;
            }
            for (Map<String, Object> item : list) {
                Object dateObj = item.get("date");
                if (dateObj instanceof LocalDate ld) {
                    result.add(ld);
                } else if (dateObj instanceof CharSequence cs) {
                    result.add(LocalDate.parse(cs.toString()));
                } else if (dateObj != null) {
                    throw new IllegalStateException("无法解析日期：" + dateObj.getClass() + " value=" + dateObj);
                }
            }
            return result;
        }

        /**
         * 构造一个 Yaml 实例，禁用默认的 timestamp 解析（让 ISO date 保持字符串），
         * 避免引入 {@code java.util.Date}，并通过 ArchUnit 的禁用规则。
         */
        private static Yaml newYaml() {
            LoaderOptions options = new LoaderOptions();
            SafeConstructor constructor = new SafeConstructor(options) {
                {
                    yamlConstructors.put(Tag.TIMESTAMP, new AbstractConstruct() {
                        @Override
                        public Object construct(Node node) {
                            return ((ScalarNode) node).getValue();
                        }
                    });
                }
            };
            return new Yaml(constructor);
        }
    }

    // ===== 包私有：仅供测试访问的统计信息 =====
    Map<String, Integer> stats() {
        Map<String, Integer> m = new HashMap<>();
        m.put("holidays", snapshot.holidays.size());
        m.put("extraClosures", snapshot.extraClosures.size());
        m.put("halfDays", snapshot.halfDays.size());
        return m;
    }
}
