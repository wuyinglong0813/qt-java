# qt-signal-dispatch-service

**状态**：P0 占位。MVP 阶段对接 Web 控制台 + WebSocket / SSE 推送。

## 职责
- 信号推送渠道适配（Web / 邮件 / IM / 短信，按配置启用）
- 推送前合规审查（`ComplianceWordingValidator`）
- 推送前 disclaimer 注入

## 合规红线
- 默认渠道仅 Web 控制台可见（内部），其他渠道默认关闭
- 推送内容禁止包含「推荐 / 买入 / 卖出」等指令性词汇
- 每条推送强制带 `DisclaimerConstants.DEFAULT_DISCLAIMER`
