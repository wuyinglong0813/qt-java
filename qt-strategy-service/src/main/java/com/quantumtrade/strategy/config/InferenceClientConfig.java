package com.quantumtrade.strategy.config;

import com.quantumtrade.strategy.adapter.inference.InferenceClient;
import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(InferenceClientProperties.class)
public class InferenceClientConfig {

    @Bean
    public RestClient inferenceRestClient(InferenceClientProperties props) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(props.getConnectTimeoutMs()));
        factory.setReadTimeout(Duration.ofMillis(props.getReadTimeoutMs()));
        return RestClient.builder()
                .baseUrl(props.getBaseUrl())
                .requestFactory(factory)
                .build();
    }

    @Bean
    public InferenceClient inferenceClient(RestClient inferenceRestClient,
                                           InferenceClientProperties props) {
        return new InferenceClient(inferenceRestClient, props);
    }
}
