package com.quantumtrade.factor;

import static org.assertj.core.api.Assertions.assertThat;

import com.quantumtrade.factor.domain.FactorMetadata;
import com.quantumtrade.factor.domain.FactorRegistry;
import com.quantumtrade.factor.infrastructure.FactorComputerRegistry;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * 启动期加载 factor-catalog 全部 YAML 并注册 8 个 P0 FactorComputer。
 *
 * <p>测试通过 spring.config 在 src/test/resources/application.yml 强制设置 catalog dir 指向项目内的真实目录，
 * 避免依赖工作目录路径推断。
 */
@SpringBootTest
class FactorServiceApplicationTests {

    /** P0 阶段必须实现的 8 个 FactorComputer。 */
    private static final int EXPECTED_COMPUTER_COUNT = 8;

    @Autowired FactorRegistry factorRegistry;
    @Autowired FactorComputerRegistry computerRegistry;

    @Test
    void loadsAllFactorsFromCatalogAndRegistersEightComputers() {
        assertThat(factorRegistry).isNotNull();
        // catalog 中的因子总数会随业务演进；当前应该 ≥ 8（P0 集合 + 阶段 B blocked 集合）
        assertThat(factorRegistry.size()).isGreaterThanOrEqualTo(EXPECTED_COMPUTER_COUNT);

        // 8 个 P0 FactorComputer 必须全部注册成功
        assertThat(computerRegistry.size()).isEqualTo(EXPECTED_COMPUTER_COUNT);

        // 关键单点抽查
        for (String id : new String[]{
                "ma5_close", "ma10_close", "ma20_close",
                "ma_cross_5_20", "mom_20d_return", "vol_20d_realized",
                "rsi14_close", "macd_hist"
        }) {
            assertThat(computerRegistry.find(id, "1.0.0"))
                    .as("FactorComputer for " + id + " should be registered")
                    .isPresent();
        }

        FactorMetadata mom = factorRegistry.find("mom_20d_return", "1.0.0").orElse(null);
        assertThat(mom).isNotNull();
        assertThat(mom.pitSafe()).isTrue();
        assertThat(mom.category()).isEqualTo("price_volume");
    }
}
