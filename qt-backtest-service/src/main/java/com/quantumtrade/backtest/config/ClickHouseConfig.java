package com.quantumtrade.backtest.config;

import com.clickhouse.jdbc.ClickHouseDataSource;
import com.zaxxer.hikari.HikariConfig;
import com.zaxxer.hikari.HikariDataSource;
import javax.sql.DataSource;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.jdbc.core.JdbcTemplate;

@Configuration
public class ClickHouseConfig {

    @Bean
    @ConfigurationProperties(prefix = "qt.backtest.clickhouse")
    public ClickHouseProperties clickHouseProperties() {
        return new ClickHouseProperties();
    }

    @Bean
    public JdbcTemplate clickHouseJdbcTemplate(ClickHouseProperties props) {
        HikariConfig config = new HikariConfig();
        config.setJdbcUrl(props.getUrl());
        config.setUsername(props.getUser());
        config.setPassword(props.getPassword());
        config.setMaximumPoolSize(props.getPoolSize());
        config.setMinimumIdle(1);
        config.setConnectionTimeout(10000);
        config.setIdleTimeout(300000);
        HikariDataSource ds = new HikariDataSource(config);
        return new JdbcTemplate(ds);
    }

    public static class ClickHouseProperties {
        private String url = "jdbc:ch://localhost:8123/qt";
        private String user = "default";
        private String password = "";
        private int poolSize = 4;

        public String getUrl() { return url; }
        public void setUrl(String url) { this.url = url; }
        public String getUser() { return user; }
        public void setUser(String user) { this.user = user; }
        public String getPassword() { return password; }
        public void setPassword(String password) { this.password = password; }
        public int getPoolSize() { return poolSize; }
        public void setPoolSize(int poolSize) { this.poolSize = poolSize; }
    }
}
