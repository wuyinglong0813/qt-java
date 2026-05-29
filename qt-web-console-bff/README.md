# qt-web-console-bff

**状态**：P0 占位。MVP 阶段实现：聚合 signal-dispatch / factor-service / backtest-service 数据给前端。

## 职责
- 前端接口聚合，避免前端散调多服务
- 接口防腐：屏蔽后端 API 演进对前端的影响
- 接口缓存（Redis 短 TTL）

## 关键约束
- 仅做聚合与编排，不写业务规则
- 所有响应必须经 infra-common 统一 `ApiResponse` 封装，强制 disclaimer
