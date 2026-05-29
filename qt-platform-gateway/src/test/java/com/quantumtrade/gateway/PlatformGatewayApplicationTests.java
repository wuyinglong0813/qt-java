package com.quantumtrade.gateway;

import static org.assertj.core.api.Assertions.assertThat;

import com.quantumtrade.gateway.filter.TraceIdGlobalFilter;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest
class PlatformGatewayApplicationTests {

    @Autowired TraceIdGlobalFilter traceIdGlobalFilter;

    @Test
    void contextLoadsWithGatewayFilter() {
        assertThat(traceIdGlobalFilter).isNotNull();
    }
}
