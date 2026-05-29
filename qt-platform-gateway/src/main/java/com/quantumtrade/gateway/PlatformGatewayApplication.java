package com.quantumtrade.gateway;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * platform-gateway 启动类（webflux 栈）。
 *
 * <p>P0 阶段：仅启动 + actuator + traceId 全局过滤器；具体路由通过 application.yml 声明。
 * MVP 阶段加：JWT 鉴权、限流、灰度路由、跨域。
 */
@SpringBootApplication
public class PlatformGatewayApplication {

    public static void main(String[] args) {
        SpringApplication.run(PlatformGatewayApplication.class, args);
    }
}
