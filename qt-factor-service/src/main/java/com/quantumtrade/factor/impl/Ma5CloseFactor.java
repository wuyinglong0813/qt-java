package com.quantumtrade.factor.impl;

import com.quantumtrade.factor.domain.FactorRegistry;
import org.springframework.stereotype.Component;

/** MA5 收盘均价。 */
@Component
public class Ma5CloseFactor extends SimpleMovingAverageFactor {

    static final String FACTOR_ID = "ma5_close";
    static final String FACTOR_VERSION = "1.0.0";
    static final int WINDOW = 5;

    public Ma5CloseFactor(FactorRegistry registry) {
        super(registry.find(FACTOR_ID, FACTOR_VERSION).orElseThrow(
                () -> new IllegalStateException("factor metadata missing: " + FACTOR_ID)),
                WINDOW);
    }
}
