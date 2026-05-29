package com.quantumtrade.infra.web;

import com.quantumtrade.infra.response.GlobalExceptionHandler;
import org.springframework.boot.autoconfigure.AutoConfiguration;
import org.springframework.boot.autoconfigure.condition.ConditionalOnClass;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * infra-common 提供给 Servlet 栈 web 服务的自动配置。
 *
 * <p>只有当 classpath 上存在 {@link OncePerRequestFilter}（即引入了 spring-web / starter-web）时才生效。
 *
 * <p>各业务服务只需要确保启动类 {@code @ComponentScan} 或 {@code @SpringBootApplication} 默认扫描
 * {@code com.quantumtrade.infra} 包，或在 {@code META-INF/spring/AutoConfiguration.imports} 里登记本类即可生效。
 */
@AutoConfiguration
@ConditionalOnClass(OncePerRequestFilter.class)
@Import(GlobalExceptionHandler.class)
public class InfraWebAutoConfiguration {

    @Bean
    public TraceIdFilter traceIdFilter() {
        return new TraceIdFilter();
    }
}
