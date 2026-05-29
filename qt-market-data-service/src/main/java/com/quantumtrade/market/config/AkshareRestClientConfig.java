package com.quantumtrade.market.config;

import java.time.Duration;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.web.client.RestClientCustomizer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

/**
 * 调用 qt-data-adapter (Python :4081) 的 RestClient。
 *
 * <p>使用独立 Bean 名 "akshareRestClient"，便于注入时和未来其他 RestClient 区分。
 */
@Configuration
public class AkshareRestClientConfig {

    @Bean("akshareRestClient")
    public RestClient akshareRestClient(AkshareProperties props,
                                        RestClient.Builder builder,
                                        @Qualifier("akshareRequestFactory") SimpleClientHttpRequestFactory rf) {
        return builder
                .baseUrl(props.baseUrl())
                .requestFactory(rf)
                .build();
    }

    @Bean("akshareRequestFactory")
    public SimpleClientHttpRequestFactory akshareRequestFactory(AkshareProperties props) {
        SimpleClientHttpRequestFactory rf = new SimpleClientHttpRequestFactory();
        rf.setConnectTimeout(Duration.ofMillis(props.connectTimeoutMs()));
        rf.setReadTimeout(Duration.ofMillis(props.readTimeoutMs()));
        return rf;
    }

    /** 默认 RestClient.Builder 由 Spring Boot 自动配置，这里仅占位防警告。 */
    @Bean
    @org.springframework.context.annotation.Primary
    public RestClientCustomizer noopCustomizer() {
        return builder -> { /* no-op */ };
    }
}
