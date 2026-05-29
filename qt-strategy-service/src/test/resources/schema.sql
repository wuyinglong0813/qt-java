CREATE TABLE IF NOT EXISTS t_signal (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    signal_id VARCHAR(64) NOT NULL,
    as_of_epoch_ms BIGINT NOT NULL,
    symbol VARCHAR(16) NOT NULL,
    market VARCHAR(4) NOT NULL,
    strategy_id VARCHAR(64) NOT NULL,
    strategy_version VARCHAR(32) NOT NULL,
    model_id VARCHAR(64),
    model_version VARCHAR(32),
    probability DECIMAL(10,6) NOT NULL,
    confidence DECIMAL(10,6) NOT NULL,
    horizon VARCHAR(16) NOT NULL,
    risk_level VARCHAR(16) NOT NULL,
    disclaimer VARCHAR(256) NOT NULL,
    payload CLOB,
    created_at TIMESTAMP DEFAULT CURRENT_TIMESTAMP
);

CREATE UNIQUE INDEX IF NOT EXISTS uk_signal_id ON t_signal(signal_id);
