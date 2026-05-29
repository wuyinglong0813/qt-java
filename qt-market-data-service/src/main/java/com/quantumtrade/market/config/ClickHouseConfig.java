package com.quantumtrade.market.config;

import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

/**
 * ClickHouse 数据源 + JdbcTemplate。
 *
 * <p>使用 com.clickhouse:clickhouse-jdbc:0.7.x (driver = com.clickhouse.jdbc.ClickHouseDriver)。
 */
@Configuration
public class ClickHouseConfig {

    /** 独立 Bean 名，避免与未来其他 DataSource 冲突。 */
    @Bean("clickhouseDataSource")
    public DataSource clickhouseDataSource(ClickHouseProperties props) {
        HikariConfig cfg = new HikariConfig();
        cfg.setJdbcUrl(props.url());
        cfg.setUsername(props.user());
        cfg.setPassword(props.password());
        cfg.setDriverClassName("com.clickhouse.jdbc.ClickHouseDriver");
        cfg.setMaximumPoolSize(props.poolSize());
        cfg.setPoolName("qt-clickhouse-pool");
        // ClickHouse 长事务无价值，关掉自动 commit；批量插入用显式 batch
        cfg.setAutoCommit(true);
        // 连接验证：ClickHouse HTTP 端口
        cfg.setConnectionTestQuery("SELECT 1");
        return new HikariDataSource(cfg);
    }

    @Bean("clickhouseJdbcTemplate")
    public JdbcTemplate clickhouseJdbcTemplate(
            @org.springframework.beans.factory.annotation.Qualifier("clickhouseDataSource")
            DataSource ds) {
        JdbcTemplate jt = new JdbcTemplate(ds);
        jt.setQueryTimeout(15);
        return jt;
    }
}
