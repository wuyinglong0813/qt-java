package com.quantumtrade.strategy.strategies;

import com.quantumtrade.strategy.adapter.factor.FactorValueClient;
import com.quantumtrade.strategy.config.StrategyGenerateProperties;
import com.quantumtrade.strategy.domain.Candidate;
import com.quantumtrade.strategy.domain.Strategy;
import com.quantumtrade.strategy.domain.SymbolFactorSnapshot;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 规则型候选生成策略（Stage C P0）。
 *
 * <p>从 factor-service 读取已落库因子，按配置的 factorIds 筛选候选标的。
 * factorIds 支持逗号分隔列表或 "*"/"all" 自动发现。
 * 仅当 input 为空时执行生成（责任链 seed 阶段）。
 */
@Component
@Order(10)
@ConditionalOnProperty(name = "qt.strategy.generate.mode", havingValue = "rules")
public class FactorRulesGeneratorStrategy implements Strategy {

    static final String STRATEGY_ID = "factor_rules_v1";
    static final String VERSION = "1.0.0";

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final FactorValueClient factorClient;
    private final StrategyGenerateProperties props;
    private final List<String> factorIds;
    private final boolean discoverAll;

    public FactorRulesGeneratorStrategy(FactorValueClient factorClient,
                                         StrategyGenerateProperties props) {
        this.factorClient = factorClient;
        this.props = props;
        String raw = props.getFactorIds();
        if (raw == null || raw.isBlank() || "*".equals(raw.trim()) || "all".equalsIgnoreCase(raw.trim())) {
            this.factorIds = List.of();
            this.discoverAll = true;
        } else {
            this.factorIds = Arrays.stream(raw.split(","))
                    .map(String::trim)
                    .filter(s -> !s.isEmpty())
                    .toList();
            this.discoverAll = false;
        }
    }

    @Override
    public String id() {
        return STRATEGY_ID;
    }

    @Override
    public String version() {
        return VERSION;
    }

    @Override
    public List<Candidate> apply(Instant asOf, List<Candidate> input) {
        if (input != null && !input.isEmpty()) {
            return input;
        }
        LocalDate tradeDate = asOf.atZone(SHANGHAI).toLocalDate();
        Map<String, SymbolFactorSnapshot> snapshots =
                SymbolFactorSnapshot.fromRemoteRows(factorClient.listValues(tradeDate));

        List<Candidate> out = new ArrayList<>();
        for (SymbolFactorSnapshot snap : snapshots.values()) {
            Candidate c = evaluate(snap);
            if (c != null) {
                out.add(c);
            }
        }
        return out;
    }

    Candidate evaluate(SymbolFactorSnapshot snap) {
        List<String> effectiveIds = discoverAll ? new ArrayList<>(snap.factorIds()) : factorIds;
        if (effectiveIds.isEmpty()) {
            return null;
        }

        // 确保所有必需的因子都有值
        for (String fid : effectiveIds) {
            if (snap.factor(fid) == null) {
                return null;
            }
        }

        double probability = 0.55;
        List<String> riskNotes = new ArrayList<>();
        boolean hasSignal = false;

        for (String fid : effectiveIds) {
            BigDecimal bd = snap.factor(fid);
            if (bd == null) continue;
            double v = bd.doubleValue();
            // 因子值 > 0 视为正向信号
            if (v > 0) {
                hasSignal = true;
                probability += Math.min(0.15, v * 0.5);
            }
        }

        if (!hasSignal) return null;

        probability = clamp(probability, 0.05, 0.95);

        Candidate.Market market = parseMarket(snap.market());
        Candidate c = Candidate.of(snap.symbol(), market, probability, 0.65);

        for (String fid : effectiveIds) {
            BigDecimal bd = snap.factor(fid);
            if (bd != null) {
                c = c.withReason(fid, format(bd.doubleValue()));
            }
        }

        c = c.withRiskNote("规则型候选：配置因子 (" + effectiveIds.size() + " 个) 综合评分")
                .withRiskNote("本输出为辅助研究信号，不含买卖指令");

        return c;
    }

    static Candidate.Market parseMarket(String market) {
        if (market == null) return Candidate.Market.SH;
        return switch (market.toUpperCase()) {
            case "SZ" -> Candidate.Market.SZ;
            case "BJ" -> Candidate.Market.BJ;
            default -> Candidate.Market.SH;
        };
    }

    private static double clamp(double v, double min, double max) {
        return Math.max(min, Math.min(max, v));
    }

    private static String format(double v) {
        return BigDecimal.valueOf(v).setScale(6, RoundingMode.HALF_UP).toPlainString();
    }
}
