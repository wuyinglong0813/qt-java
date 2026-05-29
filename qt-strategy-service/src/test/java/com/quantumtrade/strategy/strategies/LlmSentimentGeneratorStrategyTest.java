package com.quantumtrade.strategy.strategies;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

import com.quantumtrade.strategy.adapter.data.DataAdapterClient;
import com.quantumtrade.strategy.adapter.factor.FactorValueClient;
import com.quantumtrade.strategy.adapter.factor.RemoteFactorValueDto;
import com.quantumtrade.strategy.adapter.inference.InferenceClient;
import com.quantumtrade.strategy.adapter.inference.InferenceClient.SentimentOutcome;
import com.quantumtrade.strategy.config.StrategyGenerateProperties;
import com.quantumtrade.strategy.domain.Candidate;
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
class LlmSentimentGeneratorStrategyTest {

    private static final ZoneId SHANGHAI = ZoneId.of("Asia/Shanghai");

    @Mock FactorValueClient factorClient;
    @Mock DataAdapterClient dataAdapterClient;
    @Mock InferenceClient inferenceClient;

    private LlmSentimentGeneratorStrategy strategy;
    private StrategyGenerateProperties props;

    @BeforeEach
    void setUp() {
        props = new StrategyGenerateProperties();
        props.setMinSentimentScore(0.1);
        props.setMaxLlmSymbols(10);
        props.setNewsLimit(3);
        strategy = new LlmSentimentGeneratorStrategy(
                factorClient, dataAdapterClient, inferenceClient, props);
    }

    @Test
    void apply_generates_candidate_when_sentiment_positive() {
        LocalDate asOf = LocalDate.of(2026, 5, 25);
        when(factorClient.listValues(asOf)).thenReturn(List.of(
                new RemoteFactorValueDto("mom_20d_return", "1.0.0", "600519", "SH",
                        asOf.toString(), BigDecimal.ONE, null)));
        when(dataAdapterClient.fetchNewsHeadlines(eq("600519"), anyInt()))
                .thenReturn(List.of("业绩说明会释放积极信号"));
        when(inferenceClient.scoreSentiment(eq("600519"), eq("SH"), anyList()))
                .thenReturn(new SentimentOutcome(true, 0.4, "偏正面"));

        Instant instant = asOf.atTime(15, 0).atZone(SHANGHAI).toInstant();
        List<Candidate> out = strategy.apply(instant, List.of());

        assertThat(out).hasSize(1);
        assertThat(out.get(0).symbol()).isEqualTo("600519");
        assertThat(out.get(0).probability()).isEqualTo(0.7);
        assertThat(out.get(0).reasons()).containsKey("news_sentiment_24h");
    }

    @Test
    void apply_skips_low_sentiment() {
        LocalDate asOf = LocalDate.of(2026, 5, 25);
        when(factorClient.listValues(asOf)).thenReturn(List.of(
                new RemoteFactorValueDto("mom_20d_return", "1.0.0", "000001", "SZ",
                        asOf.toString(), BigDecimal.ONE, null)));
        when(dataAdapterClient.fetchNewsHeadlines(eq("000001"), anyInt()))
                .thenReturn(List.of("监管问询"));
        when(inferenceClient.scoreSentiment(eq("000001"), eq("SZ"), anyList()))
                .thenReturn(new SentimentOutcome(true, -0.2, "偏负面"));

        List<Candidate> out = strategy.apply(asOf.atTime(15, 0).atZone(SHANGHAI).toInstant(), List.of());
        assertThat(out).isEmpty();
    }
}
