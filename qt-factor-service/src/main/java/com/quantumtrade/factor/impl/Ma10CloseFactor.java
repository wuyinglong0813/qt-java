package com.quantumtrade.factor.impl;

import com.quantumtrade.factor.domain.FactorRegistry;
import org.springframework.stereotype.Component;

/** MA10 收盘均价。 */
@Component
public class Ma10CloseFactor extends SimpleMovingAverageFactor {

    static final String FACTOR_ID = "ma10_close";
    static final String FACTOR_VERSION = "1.0.0";
    static final int WINDOW = 10;

    public Ma10CloseFactor(FactorRegistry registry) {
        super(registry.find(FACTOR_ID, FACTOR_VERSION).orElseThrow(
                () -> new IllegalStateException("factor metadata missing: " + FACTOR_ID)),
                WINDOW);
    }
}
