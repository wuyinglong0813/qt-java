package com.quantumtrade.infra.jackson;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.format.DateTimeFormatter;

import com.fasterxml.jackson.core.JsonGenerator;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.SerializationFeature;
import com.fasterxml.jackson.databind.SerializerProvider;
import com.fasterxml.jackson.databind.module.SimpleModule;
import com.fasterxml.jackson.databind.ser.std.StdSerializer;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateSerializer;
import com.fasterxml.jackson.datatype.jsr310.ser.LocalDateTimeSerializer;
import com.fasterxml.jackson.datatype.jsr310.ser.ZonedDateTimeSerializer;

import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.jackson.Jackson2ObjectMapperBuilderCustomizer;
import org.springframework.context.annotation.Bean;

/**
 * 全局 Jackson 配置。
 *
 * <p>规约：
 * <ul>
 *   <li>BigDecimal 输出统一为 plain string（避免科学计数法），DTO 中价格 scale=4 / 金额 scale=2 / 因子 scale=6 已在
 *       值对象内固化</li>
 *   <li>反序列化忽略未知字段（兼容契约 append-only 演进）</li>
 *   <li>序列化日期不用时间戳，统一 ISO-8601；ZonedDateTime 默认带时区</li>
 *   <li>不输出 null 字段则由各业务自行控制，本配置不做全局压制（避免误伤可空业务字段）</li>
 * </ul>
 */
@AutoConfiguration
public class JacksonConfig {

    @Bean
    public Jackson2ObjectMapperBuilderCustomizer jacksonCustomizer() {
        return builder -> {
            builder.modules(buildJavaTimeModule(), buildMoneyModule());
            builder.featuresToDisable(
                    SerializationFeature.WRITE_DATES_AS_TIMESTAMPS,
                    DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
            builder.featuresToEnable(
                    SerializationFeature.WRITE_BIGDECIMAL_AS_PLAIN);
        };
    }

    private JavaTimeModule buildJavaTimeModule() {
        JavaTimeModule m = new JavaTimeModule();
        m.addSerializer(java.time.LocalDate.class,
                new LocalDateSerializer(DateTimeFormatter.ofPattern("yyyy-MM-dd")));
        m.addSerializer(java.time.LocalDateTime.class,
                new LocalDateTimeSerializer(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        m.addSerializer(java.time.ZonedDateTime.class,
                new ZonedDateTimeSerializer(DateTimeFormatter.ISO_ZONED_DATE_TIME));
        return m;
    }

    private SimpleModule buildMoneyModule() {
        SimpleModule m = new SimpleModule("MoneyModule");
        // BigDecimal 直接走默认 plain 输出（WRITE_BIGDECIMAL_AS_PLAIN 已开），此处主要为未来扩展自定义包装类型预留
        m.addSerializer(BigDecimal.class, new StdSerializer<BigDecimal>(BigDecimal.class) {
            @Override
            public void serialize(BigDecimal value, JsonGenerator gen, SerializerProvider providers)
                    throws java.io.IOException {
                gen.writeNumber(value.setScale(value.scale(), RoundingMode.HALF_UP).toPlainString());
            }
        });
        return m;
    }
}
