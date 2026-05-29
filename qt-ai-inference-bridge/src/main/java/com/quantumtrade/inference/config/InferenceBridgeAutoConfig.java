package com.quantumtrade.inference.config;

import com.quantumtrade.inference.client.InferenceClient;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 自动配置：将 InferenceClient 暴露为 Spring Bean。
 * 下游服务添加依赖后即可 @Autowired 使用。
 */
@Configuration
@EnableConfigurationProperties(InferenceBridgeProperties.class)
public class InferenceBridgeAutoConfig {

    @Bean
    @ConditionalOnMissingBean
    public InferenceClient inferenceClient(InferenceBridgeProperties props) {
        return new InferenceClient(props);
    }
}
