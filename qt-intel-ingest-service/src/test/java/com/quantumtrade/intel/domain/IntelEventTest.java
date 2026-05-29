package com.quantumtrade.intel.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class IntelEventTest {

    @Test
    void fromNews_createsValidEvent() {
        IntelEvent ev = IntelEvent.fromNews("600519", "贵州茅台发布年报", "eastmoney",
                1716912000000L, System.currentTimeMillis());

        assertThat(ev.eventId()).startsWith("news:eastmoney:600519:");
        assertThat(ev.category()).isEqualTo(IntelEvent.Category.NEWS);
        assertThat(ev.source()).isEqualTo("eastmoney");
        assertThat(ev.title()).isEqualTo("贵州茅台发布年报");
        assertThat(ev.relatedSymbols()).containsExactly("600519");
        assertThat(ev.dedupHash()).isNotEmpty();
        assertThat(ev.ingestEpochMs()).isGreaterThan(0);
    }

    @Test
    void dedupHash_sameTitle_producesSameHash() {
        long obs = System.currentTimeMillis();
        IntelEvent e1 = IntelEvent.fromNews("600519", "same title", "eastmoney", null, obs);
        IntelEvent e2 = IntelEvent.fromNews("600519", "same title", "eastmoney", null, obs);
        assertThat(e1.dedupHash()).isEqualTo(e2.dedupHash());
    }

    @Test
    void dedupHash_differentTitle_producesDifferentHash() {
        long obs = System.currentTimeMillis();
        IntelEvent e1 = IntelEvent.fromNews("600519", "title A", "eastmoney", null, obs);
        IntelEvent e2 = IntelEvent.fromNews("600519", "title B", "eastmoney", null, obs);
        assertThat(e1.dedupHash()).isNotEqualTo(e2.dedupHash());
    }

    @Test
    void eventFields_areImmutable() {
        long obs = System.currentTimeMillis();
        IntelEvent ev = IntelEvent.fromNews("000001", "test", "sina", 1000L, obs);
        assertThat(ev.occurEpochMs()).isEqualTo(1000L);
        assertThat(ev.observableEpochMs()).isEqualTo(obs);
        assertThat(ev.summary()).isNull();
        assertThat(ev.tags()).isEmpty();
    }
}
