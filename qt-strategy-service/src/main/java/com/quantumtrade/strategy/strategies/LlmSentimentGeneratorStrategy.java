package com.quantumtrade.strategy.strategies;

import com.quantumtrade.strategy.adapter.data.DataAdapterClient;
import com.quantumtrade.strategy.adapter.factor.FactorValueClient;
import com.quantumtrade.strategy.adapter.factor.RemoteFactorValueDto;
import com.quantumtrade.strategy.adapter.inference.InferenceClient;
import com.quantumtrade.strategy.adapter.inference.InferenceClient.SentimentOutcome;
import com.quantumtrade.strategy.config.StrategyGenerateProperties;
import com.quantumtrade.strategy.domain.Candidate;
import com.quantumtrade.strategy.domain.Strategy;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/**
 * 纯 LLM 候选生成：拉新闻 → DeepSeek 情感分 → 映射为概率/置信度。
 *
 * <p>仅当责任链 input 为空时作为 seed 阶段执行。
 */
@Component
@Order(10)
@ConditionalOnProperty(name = "qt.strategy.generate.mode", havingValue = "llm", matchIfMissing = true)
public class LlmSentimentGeneratorStrategy implements Strategy {

    private static final Logger log = LoggerFactory.getLogger(LlmSentimentGeneratorStrategy.class);

    static final String STRATEGY_ID = "llm_sentiment_v1";
    static final String VERSION = "1.0.0";
    private static final String REASON_KEY = "news_sentiment_24h";

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    private final FactorValueClient factorClient;
    private final DataAdapterClient dataAdapterClient;
    private final InferenceClient inferenceClient;
    private final StrategyGenerateProperties props;

    public LlmSentimentGeneratorStrategy(FactorValueClient factorClient,
                                         DataAdapterClient dataAdapterClient,
                                         InferenceClient inferenceClient,
                                         StrategyGenerateProperties props) {
        this.factorClient = factorClient;
        this.dataAdapterClient = dataAdapterClient;
        this.inferenceClient = inferenceClient;
        this.props = props;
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
        List<SymbolMarket> universe = resolveUniverse(tradeDate);
        int limit = Math.min(props.getMaxLlmSymbols(), universe.size());
        List<Candidate> out = new ArrayList<>();

        for (int i = 0; i < limit; i++) {
            SymbolMarket sm = universe.get(i);
            List<String> headlines = dataAdapterClient.fetchNewsHeadlines(sm.symbol(), props.getNewsLimit());
            if (headlines.isEmpty()) {
                headlines = List.of("（暂无相关新闻标题，按中性处理）");
            }
            SentimentOutcome sentiment = inferenceClient.scoreSentiment(
                    sm.symbol(), sm.market(), headlines);
            if (!sentiment.ok()) {
                continue;
            }
            if (sentiment.score() < props.getMinSentimentScore()) {
                continue;
            }
            double probability = mapScoreToProbability(sentiment.score());
            double confidence = mapScoreToConfidence(sentiment.score());
            Candidate.Market market = parseMarket(sm.market());
            Candidate c = Candidate.of(sm.symbol(), market, probability, confidence)
                    .withReason(REASON_KEY, format(sentiment.score()))
                    .withRiskNote("纯 LLM 候选：基于近 24h 新闻情感，非因子规则筛选")
                    .withRiskNote(sentiment.rationale().isBlank()
                            ? "情感模型未返回说明"
                            : sentiment.rationale())
                    .withRiskNote("本输出为辅助研究信号，不含买卖指令");
            if (sentiment.score() > 0.5) {
                c = c.withRiskLevel(Candidate.RiskLevel.HIGH);
            }
            out.add(c);
        }

        log.info("llm sentiment generate asOf={} scanned={} candidates={}",
                tradeDate, limit, out.size());
        return out;
    }

    private List<SymbolMarket> resolveUniverse(LocalDate tradeDate) {
        Set<String> seen = new LinkedHashSet<>();
        List<SymbolMarket> list = new ArrayList<>();
        for (RemoteFactorValueDto row : factorClient.listValues(tradeDate)) {
            if (!seen.add(row.symbol())) {
                continue;
            }
            list.add(new SymbolMarket(row.symbol(), row.market()));
        }
        return list;
    }

    static double mapScoreToProbability(double score) {
        double p = (score + 1.0) / 2.0;
        return Math.max(0.05, Math.min(0.95, p));
    }

    static double mapScoreToConfidence(double score) {
        return Math.max(0.35, Math.min(0.9, 0.45 + Math.abs(score) * 0.35));
    }

    static Candidate.Market parseMarket(String market) {
        if (market == null) {
            return Candidate.Market.SH;
        }
        return switch (market.toUpperCase()) {
            case "SZ" -> Candidate.Market.SZ;
            case "BJ" -> Candidate.Market.BJ;
            default -> Candidate.Market.SH;
        };
    }

    private static String format(double v) {
        return BigDecimal.valueOf(v).setScale(4, RoundingMode.HALF_UP).toPlainString();
    }

    private record SymbolMarket(String symbol, String market) {
    }
}
