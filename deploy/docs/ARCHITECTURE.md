# 架构总览 — QuantumTrade 量化辅助交易平台

> 本文档是平台架构的唯一可信来源。任何模块新增 / 变更前必须先更新本文档。

## 1. 目标与边界

### 1.1 目标

为个人 / 小团队的二级市场 A 股研究提供工程级辅助：

1. **实时情报汇聚**：行情、公告、新闻、研报、龙虎榜、北向、社媒
2. **NLP / ML / LLM 分析**：识别中短期具备「上涨概率较高」的候选标的
3. **可解释信号生成**：附带因子贡献、关联情报、风险提示
4. **回测与模拟**：策略上线前必须经过回测 + paper trading
5. **辅助研究输出**：信号 = **候选 + 概率 + 解释**，**禁止**直接转交易指令

### 1.2 非目标（明确不做）

- **不做客户端高频交易引擎**
- **不做投资顾问 / 投顾业务**
- **不替用户做投资决策**
- **不存储用户证券账户密码**
- **不公开发布信号到非内部受控渠道**

### 1.3 受众与场景

| 角色 | 主要场景 |
|---|---|
| 研究员 / 量化作者 | 浏览候选清单、查看因子贡献、对比回测、调优策略 |
| 风控 / 合规 | 审计审批实盘开关、复核违规词、查看审计日志 |
| 运维 | 监控 SLO、处置告警、版本灰度 |

## 2. 顶层架构图

> 完整的「三仓拓扑 / 顶层架构 / 信号时序 / 调用矩阵 / 部署拓扑」5 张图集中放在仓库根目录 [`README.md` → 架构全景](../../README.md#架构全景) 一节，本文档只维护文字层面的**设计取舍、强约束、ADR**，避免图被两处分头维护。
>
> 若你刚到这个项目：建议先读根 README 的「图 1～图 5」，再回到本文档读 §3 起的约束与决策。

## 3. 分层与职责（强约束）

| 层 | 仓库 / 模块 | 职责 | 红线 |
|---|---|---|---|
| **L0 契约** | `contracts/` + `factor-catalog/` | 跨语言契约（proto / Avro / OpenAPI / 错误码 / 因子目录） | 任何变更必须先改本层，再改后端 / 前端；append-only |
| **L1 基础设施** | `qt-infra-common/` + `qt-common` | Clock / Money / 错误码 / 合规 / Trace / Disclaimer / 审计骨架 | 业务代码禁止重复造轮子 |
| **L2 数据接入** | `qt-market-data-service` / `qt-intel-ingest-service` | 外部数据归一、清洗、去重、发 Kafka | 必须保留原始快照 + 数据校验 + DQC 指标 |
| **L3 计算与策略** | `qt-factor-service` / `qt-strategy-service` / `qt-ai-inference-bridge` | 因子计算、策略编排、模型推理调度 | 必须 PIT 一致；禁止读 `as_of` 之后数据 |
| **L4 风控与合规** | `qt-risk-service` | 限额 / 黑白名单 / 熔断 / 合规话术 / 实盘下单网关 | 实盘默认关闭 + fail-fast |
| **L5 应用与展示** | `qt-platform-gateway` / `qt-web-console-bff` / Vue3 前端 | 路由、鉴权、聚合、可视化 | Controller 保持薄；前端必须带 disclaimer |
| **L6 可观测** | Prometheus / Grafana / Loki | 指标、日志、链路 | 强制 traceId；合规告警零容忍 |

## 4. 服务分布与端口

### 4.1 Java（端口 308x）

| 服务 | 端口 | 类型 | 关键能力 |
|---|---|---|---|
| qt-platform-gateway | 3080 | WebFlux | 路由 / TraceId 全局过滤 |
| qt-market-data-service | 3081 | Web | K 线接入 / 清洗 / Kafka 分发 |
| qt-factor-service | 3082 | Web | factor-catalog 启动加载 + 因子计算 |
| qt-risk-service | 3083 | Web | OrderGatewayPort + 实盘 fail-fast |
| qt-strategy-service | 3084 | Web | Strategy SPI + 责任链 + 信号生成 |
| qt-intel-ingest-service / qt-ai-inference-bridge / qt-backtest-service / qt-signal-dispatch-service / qt-web-console-bff | 3085-3089（预留） | 占位 | MVP 阶段实现 |

### 4.2 Python（端口 408x）

| 服务 | 端口 | 类型 | 关键能力 |
|---|---|---|---|
| ai-inference | 4080 | FastAPI | NLP / 概率模型推理（gRPC + HTTP） |

### 4.3 前端（端口 5173）

Vue3 + Vite + Element Plus，开发期 vite proxy 转 3080。

### 4.4 基础设施（参考 `deploy/README.md`）

| 服务 | 端口 |
|---|---|
| Kafka | 9092 |
| Redis | 6379 |
| MySQL | 3307 |
| ClickHouse | 8123 / 9001 |
| MinIO | 9000 / 9091 |
| Nacos | 8848 |
| Prometheus | 9090 |
| Grafana | 3001 |
| Loki | 3100 |

## 5. 关键数据流

### 5.1 单一信号生成时序（典型）

> 时序图见根 [`README.md` → 图 3：端到端信号生成时序](../../README.md#图-3端到端信号生成时序一条-k-线--一条候选信号)。
> 本文档只列**约束**，避免图分散。

### 5.2 关键时序约束

- **PIT 时间**：`as_of` 在整个链路透传，禁止任何环节读取 `> as_of` 数据
- **traceId**：网关入口生成（或上游透传），跨进程 / 跨语言 / 跨 Kafka 都要带
- **超时**：单次 RPC 200ms，单次因子计算 50ms，端到端单信号 < 1s

## 6. 横切关注点

### 6.1 时间与日历

- 统一注入 `Clock`（Java `ClockProvider` / Python `SystemClock`）
- 交易日历用 `TradingCalendarService`（A 股节假日 + 半日 + 交易时段）
- **禁止** `LocalDateTime.now()` / `datetime.now()` 散落业务代码（ArchUnit 强制）

### 6.2 数值类型

| 场景 | 类型 | 精度 |
|---|---|---|
| 金额 | Java `Money` / Python `Decimal` | scale=2 (Yuan) |
| 价格 | Java `Price` / Python `Decimal` | scale=4 |
| 因子值 | Java `FactorValue` / Python `Decimal` | scale=6 |
| 概率 / 置信度 | `double` / `float` | [0,1] |

- 业务字段 **禁止** `double` / `float`（ArchUnit 强制）
- 概率 / IC 等无量纲数允许 `double`

### 6.3 错误码与异常

- 全局错误码集中在 `contracts/errors/error-codes.yaml`（25 项，append-only）
- 三端（Java / Python / 前端）各自映射到 `ErrorCode` / `ErrorCode enum` / 拦截器
- Python CI 强制同源校验（`test_python_codes_match_contracts_yaml`）

### 6.4 全链路 traceId

- HTTP 头：`X-Trace-Id`
- 日志 MDC：`traceId`
- Kafka header：`X-Trace-Id`
- gRPC metadata：`trace-id`
- 前端：axios 拦截器自动注入；优先用上游响应头透传

### 6.5 合规与免责

- 强制 disclaimer：API `ApiResponse.disclaimer`（不可为空）+ 前端 `DisclaimerBanner`（不可关闭）
- 违规词清单：`qt-infra-common.ComplianceWordingValidator` + `qt_common.compliance`（同源）
- 实盘下单：默认关闭 + fail-fast + 审批人 + KMS 密钥引用

### 6.6 可观测

- **指标**（Micrometer + Prometheus）：JVM / HTTP / DB / Kafka / 业务（PIT 违反 / 合规违规 / 实盘开关 / 模型降级）
- **日志**（Logback + Loki）：结构化 + traceId + level + service
- **链路**（OpenTelemetry + Jaeger）：MVP 阶段引入

## 7. 演进路线

```mermaid
gantt
    title QuantumTrade 演进路线
    dateFormat YYYY-MM-DD
    axisFormat %Y-%m

    section P0 (本轮)
    契约 + 因子目录 + 三端骨架 + Docker Compose      :p0, 2026-05-25, 7d

    section MVP
    AKShare 行情接入 + ClickHouse 落库               :2026-06-01, 14d
    8 个 P0 因子完整实现 + 单测                       :2026-06-08, 10d
    LightGBM 概率模型 + ai-inference gRPC            :2026-06-12, 14d
    策略链真实化（黑白名单 / 涨跌停 / 排序）          :2026-06-22, 7d
    Web 控制台候选清单 + 详情联调通                  :2026-06-26, 7d
    回测服务 + 评估指标 + MLflow 接入                :2026-07-01, 14d

    section 增强
    龙虎榜 / 北向 / 公告情报接入                     :2026-07-10, 14d
    LLM 网关 + 解释生成                              :2026-07-20, 14d
    实盘下单接口（默认关闭 + 审批流）                 :2026-08-15, 14d
```

## 8. 关键决策记录（ADR 摘要）

| # | 决策 | 理由 |
|---|---|---|
| ADR-1 | 单仓 + 多 module（Java） | 统一 BOM / 跨模块重构方便；上线再拆 |
| ADR-2 | 跨语言契约放在 Java 仓 | 仅一份事实源；Python / 前端通过环境变量引用 |
| ADR-3 | uv workspace 管理 Python | 比 Poetry 快一个数量级；原生支持 workspace |
| ADR-4 | qt-infra-common 走 AutoConfiguration | 业务模块零侵入；标准 Spring Boot starter 模式 |
| ADR-5 | qt-risk-service 实盘 fail-fast | 默认安全态 > 灵活性；启动期阻断错误配置 |
| ADR-6 | factor-catalog 用 YAML + JSON Schema 校验 | 元数据先行；代码实现与目录强绑定 |
| ADR-7 | 信号必带 disclaimer | API schema 强制 `min_length=1`；前端不可关闭 |

## 9. 阅读地图

| 想了解 | 阅读 |
|---|---|
| 全景图 / 调用拓扑 / 部署拓扑 | 根 [`README.md` → 架构全景](../../README.md#架构全景) |
| 平台架构设计取舍 / ADR / 约束 | 本文档 |
| 数据治理 (PIT/DQC) | `DATA_GOVERNANCE.md` |
| 合规红线 | `COMPLIANCE.md` |
| 三端开发 | `DEVELOPMENT_GUIDE.md` |
| 起停 / 部署 / 应急 | `OPERATIONS.md` |
| 契约规范 | `contracts/README.md` |
| 因子目录规范 | `factor-catalog/README.md` |
