# qt-ai-inference-bridge

**状态**：P0 占位。MVP 阶段引入 gRPC stub（基于 `contracts/proto/inference.proto`）。

## 职责
- 封装 Python `ai-inference-service` 调用（gRPC 首选 / HTTP 兜底）
- 超时 / 重试 / 熔断（Resilience4j）
- 模型不可用时回退到规则兜底

## 关键约束
- 单次 RPC 超时 200ms，整体调用预算 500ms
- 模型版本通过 `model_id + model_version` 显式指定，禁止漂移
- 必须传 `as_of_epoch_ms`，避免数据泄漏
