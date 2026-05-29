package com.quantumtrade.strategy.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class MySqlConfig {

    @Bean(name = "strategyDataSource", destroyMethod = "close")
    public DataSource strategyDataSource(MySqlProperties props) {
        HikariConfig cfg = new HikariConfig();
        cfg.setPoolName("qt-strategy-mysql");
        cfg.setJdbcUrl(props.getUrl());
        cfg.setUsername(props.getUser());
        cfg.setPassword(props.getPassword());
        cfg.setMaximumPoolSize(props.getPoolSize());
        cfg.setMinimumIdle(1);
        cfg.setConnectionTimeout(10_000);
        return new HikariDataSource(cfg);
    }

    @Bean(name = "strategyJdbcTemplate")
    public JdbcTemplate strategyJdbcTemplate(DataSource strategyDataSource) {
        return new JdbcTemplate(strategyDataSource);
    }
}
