package com.quantumtrade.factor.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * factor-service 专用 ClickHouse 数据源 & JdbcTemplate。
 *
 * <p>使用专用 bean 名（factorClickHouseDataSource / factorClickHouseJdbcTemplate）以避免
 * 与未来引入的业务库（MySQL）DataSource 自动装配冲突。
 */
@Configuration
public class ClickHouseConfig {

    @Bean(name = "factorClickHouseDataSource", destroyMethod = "close")
    public DataSource factorClickHouseDataSource(ClickHouseProperties props) {
        HikariConfig cfg = new HikariConfig();
        cfg.setPoolName("qt-factor-clickhouse");
        cfg.setDriverClassName("com.clickhouse.jdbc.ClickHouseDriver");
        cfg.setJdbcUrl(props.getUrl());
        cfg.setUsername(props.getUser());
        cfg.setPassword(props.getPassword());
        cfg.setMaximumPoolSize(props.getPoolSize());
        cfg.setMinimumIdle(1);
        cfg.setConnectionTimeout(10_000);
        cfg.setValidationTimeout(3_000);
        // ClickHouse JDBC 长连接友好
        cfg.setIdleTimeout(60_000);
        cfg.setMaxLifetime(300_000);
        return new HikariDataSource(cfg);
    }

    @Bean(name = "factorClickHouseJdbcTemplate")
    public JdbcTemplate factorClickHouseJdbcTemplate(DataSource factorClickHouseDataSource) {
        return new JdbcTemplate(factorClickHouseDataSource);
    }
}
