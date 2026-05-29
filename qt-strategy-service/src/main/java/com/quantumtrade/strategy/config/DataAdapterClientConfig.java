package com.quantumtrade.strategy.config;

import com.quantumtrade.strategy.adapter.data.DataAdapterClient;
import java.time.Duration;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.web.client.RestClient;

@Configuration
@EnableConfigurationProperties(DataAdapterClientProperties.class)
public class DataAdapterClientConfig {

    @Bean
    public RestClient dataAdapterRestClient(DataAdapterClientProperties props) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofMillis(props.getConnectTimeoutMs()));
        factory.setReadTimeout(Duration.ofMillis(props.getReadTimeoutMs()));
        return RestClient.builder()
                .baseUrl(props.getBaseUrl())
                .requestFactory(factory)
                .build();
    }

    @Bean
    public DataAdapterClient dataAdapterClient(RestClient dataAdapterRestClient) {
        return new DataAdapterClient(dataAdapterRestClient);
    }
}
