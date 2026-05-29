-- Stage C：信号详情扩展字段（topContributions / riskNotes / keyIntelRefs）
USE quantumtrade;

ALTER TABLE t_signal
    ADD COLUMN IF NOT EXISTS payload JSON NULL
        COMMENT '详情扩展 JSON：topContributions, riskNotes, keyIntelRefs'
        AFTER disclaimer;
