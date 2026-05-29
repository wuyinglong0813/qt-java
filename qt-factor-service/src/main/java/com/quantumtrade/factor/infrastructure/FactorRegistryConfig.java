package com.quantumtrade.factor.infrastructure;

import java.nio.file.Path;

import com.quantumtrade.factor.domain.FactorRegistry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 启动期注册因子目录到 {@link FactorRegistry}。
 *
 * <p>失败策略：fail-fast。因子加载是后续策略 / 模型 / 回测的基础，加载失败必须阻断启动。
 */
@Configuration
public class FactorRegistryConfig {

    @Bean
    public FactorRegistry factorRegistry(
            @Value("${quantumtrade.factor-catalog.dir:}") String catalogDir,
            FactorComputerRegistry computerRegistry) {
        Path resolved = FactorCatalogLoader.resolveDefaultCatalogDir(catalogDir);
        FactorCatalogLoader loader = new FactorCatalogLoader(resolved);
        FactorRegistry registry = new FactorRegistry();
        loader.loadInto(registry);
        // 加载表达式驱动的因子（YAML 中有 expression 字段的）
        loader.loadExpressionComputers(registry, computerRegistry);
        return registry;
    }
}
