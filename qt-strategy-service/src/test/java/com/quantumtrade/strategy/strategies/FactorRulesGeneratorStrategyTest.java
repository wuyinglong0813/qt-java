package com.quantumtrade.strategy.strategies;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import com.quantumtrade.strategy.adapter.factor.FactorValueClient;
import com.quantumtrade.strategy.adapter.factor.RemoteFactorValueDto;
import com.quantumtrade.strategy.config.StrategyGenerateProperties;
import com.quantumtrade.strategy.domain.Candidate;
import com.quantumtrade.strategy.domain.SymbolFactorSnapshot;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

@ExtendWith(MockitoExtension.class)
class FactorRulesGeneratorStrategyTest {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    @Mock
    private FactorValueClient factorClient;

    private StrategyGenerateProperties props;
    private FactorRulesGeneratorStrategy strategy;

    @BeforeEach
    void setUp() {
        props = new StrategyGenerateProperties();
        // 使用默认 factorIds: mom_20d_return, ma_cross_5_20, rsi14_close
        strategy = new FactorRulesGeneratorStrategy(factorClient, props);
    }

    @Test
    void evaluate_passes_when_all_factors_positive() {
        SymbolFactorSnapshot snap = new SymbolFactorSnapshot("600519", "SH", java.util.Map.of(
                "mom_20d_return", BigDecimal.valueOf(0.05),
                "ma_cross_5_20", BigDecimal.valueOf(0.02),
                "rsi14_close", BigDecimal.valueOf(50)
        ));
        Candidate c = strategy.evaluate(snap);
        assertThat(c).isNotNull();
        assertThat(c.probability()).isGreaterThan(0.55);
        assertThat(c.reasons()).containsKeys("mom_20d_return", "ma_cross_5_20", "rsi14_close");
    }

    @Test
    void evaluate_rejects_when_no_positive_factor() {
        // 所有因子值都 <= 0，不产生候选
        SymbolFactorSnapshot snap = new SymbolFactorSnapshot("600519", "SH", java.util.Map.of(
                "mom_20d_return", BigDecimal.valueOf(-0.01),
                "ma_cross_5_20", BigDecimal.valueOf(-0.02),
                "rsi14_close", BigDecimal.valueOf(-1)
        ));
        assertThat(strategy.evaluate(snap)).isNull();
    }

    @Test
    void evaluate_rejects_when_factor_missing() {
        // 缺少 rsi14_close 因子
        SymbolFactorSnapshot snap = new SymbolFactorSnapshot("600519", "SH", java.util.Map.of(
                "mom_20d_return", BigDecimal.valueOf(0.05),
                "ma_cross_5_20", BigDecimal.valueOf(0.02)
        ));
        assertThat(strategy.evaluate(snap)).isNull();
    }

    @Test
    void apply_generates_from_factor_client() {
        LocalDate asOf = LocalDate.of(2026, 5, 25);
        when(factorClient.listValues(asOf)).thenReturn(List.of(
                row("600519", "SH", "mom_20d_return", "0.050000"),
                row("600519", "SH", "ma_cross_5_20", "0.020000"),
                row("600519", "SH", "rsi14_close", "50.000000"),
                // 000001: mom is negative, but cross and rsi are positive → passes
                row("000001", "SZ", "mom_20d_return", "-0.100000"),
                row("000001", "SZ", "ma_cross_5_20", "0.010000"),
                row("000001", "SZ", "rsi14_close", "45.000000")
        ));
        Instant instant = asOf.atTime(15, 0).atZone(SHANGHAI).toInstant();
        List<Candidate> out = strategy.apply(instant, List.of());
        // 两个 symbol 都至少有一个正向因子
        assertThat(out).hasSize(2);
        assertThat(out).extracting(Candidate::symbol).contains("600519", "000001");
    }

    @Test
    void apply_respects_input_candidates() {
        // 当 input 不为空时，直接返回 input
        Candidate existing = Candidate.of("test", Candidate.Market.SH, 0.8, 0.7);
        List<Candidate> result = strategy.apply(Instant.now(), List.of(existing));
        assertThat(result).hasSize(1);
        assertThat(result.get(0).symbol()).isEqualTo("test");
    }

    @Test
    void apply_with_custom_factorIds() {
        props.setFactorIds("mom_20d_return");
        strategy = new FactorRulesGeneratorStrategy(factorClient, props);

        LocalDate asOf = LocalDate.of(2026, 5, 25);
        when(factorClient.listValues(asOf)).thenReturn(List.of(
                row("600519", "SH", "mom_20d_return", "0.050000"),
                row("000001", "SZ", "mom_20d_return", "-0.100000")
        ));
        Instant instant = asOf.atTime(15, 0).atZone(SHANGHAI).toInstant();
        List<Candidate> out = strategy.apply(instant, List.of());
        // 000001 的 mom 为负，不产生候选
        assertThat(out).hasSize(1);
        assertThat(out.get(0).symbol()).isEqualTo("600519");
    }

    private static RemoteFactorValueDto row(String symbol, String market,
                                            String factorId, String value) {
        return new RemoteFactorValueDto(
                factorId, "1.0.0", symbol, market, "2026-05-25",
                new BigDecimal(value), null);
    }
}
