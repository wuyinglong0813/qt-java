# QuantumTrade · 量化辅助交易平台

> **非投资建议**：本平台所有输出仅为辅助研究，不构成投资建议，使用者自行承担决策风险。

---

## 目录

- [平台一句话定位](#平台一句话定位)
- [三个仓库](#三个仓库)
- [仓内目录](#仓内目录)
- [架构全景](#架构全景)
  - [图 1：三仓拓扑（仓库 → 资源 → 跨仓引用）](#图-1三仓拓扑仓库--资源--跨仓引用)
  - [图 2：顶层架构（端到端分层视图）](#图-2顶层架构端到端分层视图)
  - [图 3：端到端信号生成时序（一条 K 线 → 一条候选信号）](#图-3端到端信号生成时序一条-k-线--一条候选信号)
  - [图 4：跨进程 / 跨语言调用拓扑](#图-4跨进程--跨语言调用拓扑)
  - [图 5：部署拓扑（IDE / 容器 / 浏览器边界）](#图-5部署拓扑ide--容器--浏览器边界)
- [文档地图](#文档地图)
  - [子模块 README（按需查阅）](#子模块-readme按需查阅)
  - [其他仓库的入口](#其他仓库的入口)
- [5 行版「快速开始」](#5-行版快速开始)
- [P0 当前状态](#p0-当前状态)
- [命名约定](#命名约定)
- [重要红线](#重要红线)
- [License](#license)

---

## 平台一句话定位

为个人 / 小团队的二级市场 A 股研究提供**工程级辅助**：
实时情报汇聚 → NLP / ML / LLM 分析 → 候选标的（含因子贡献、概率、风险提示）→ 回测 + 模拟 → 受控渠道推送。

**不**做高频交易引擎，**不**做投顾，**不**替用户决策。

---

## 三个仓库

| 仓库 | 路径 | 职责 |
|---|---|---|
| **Java 主仓**（本仓） | `~/IdeaProjects/wutest/QuantumTrade/` | reactor + 5 实启动服务 + 5 占位 + infra-common + **跨语言契约 / 因子目录 / 部署 / 文档** |
| **Python 仓** | `~/PycharmProjects/QuantumTrade/` | AI 推理（FastAPI 4080）+ 因子 / LLM / 回测 |
| **前端仓** | `~/WebstormProjects/QuantumTrade/` | Vue3 + Element Plus 控制台（Vite 5173） |

> **跨仓共享资源全部放在本仓**：`contracts/` `factor-catalog/` `deploy/` `deploy/docs/`。
> Python / 前端通过环境变量 `QT_CONTRACTS_DIR` / `QT_FACTOR_CATALOG_DIR` 引用本仓内的目录。

---

## 仓内目录

```
QuantumTrade/                                # ← 本仓
├── pom.xml                                  # Maven reactor（11 modules，全部带 qt- 前缀）
├── contracts/                               # 跨语言契约（proto / Avro / OpenAPI / 错误码 / 校验脚本）
├── factor-catalog/                          # 因子目录（YAML + JSON Schema + 校验脚本）
├── deploy/                                  # docker compose + 可观测性 + 5 份核心文档
│
├── qt-infra-common/                         # Spring Boot starter（Clock / Money / 错误码 / Trace / 合规 / Disclaimer）
├── qt-platform-gateway/                     # 3080  WebFlux 网关（路由 / TraceId 全局过滤）
├── qt-market-data-service/                  # 3081  行情接入 / 清洗 / Kafka 分发
├── qt-factor-service/                       # 3082  启动期加载 factor-catalog / 因子查询 / 计算
├── qt-risk-service/                         # 3083  OrderGatewayPort + 实盘 fail-fast
├── qt-strategy-service/                     # 3084  Strategy SPI + 责任链
│
├── qt-intel-ingest-service/                 # 占位（MVP 阶段实现）
├── qt-ai-inference-bridge/                  # 占位
├── qt-backtest-service/                     # 占位
├── qt-signal-dispatch-service/              # 占位
└── qt-web-console-bff/                      # 占位
```

---

## 架构全景

> 5 张图 + 1 张调用矩阵，从「三仓如何协作」到「一条 K 线如何变成一条候选信号」，再到「谁调谁、走什么协议、部在哪」。
> 更深的设计取舍、ADR、演进路线见 [`deploy/docs/ARCHITECTURE.md`](deploy/docs/ARCHITECTURE.md)。

### 图 1：三仓拓扑（仓库 → 资源 → 跨仓引用）

```mermaid
flowchart LR
    subgraph JavaRepo["📦 Java 主仓 (~/IdeaProjects/wutest/QuantumTrade)"]
        direction TB
        Reactor["qt-parent (Maven reactor)<br/>11 modules: qt-infra-common / qt-platform-gateway<br/>qt-market-data / qt-factor / qt-risk / qt-strategy<br/>+ 5 placeholders"]
        Contracts["contracts/<br/>proto · Avro · OpenAPI · error-codes.yaml"]
        FactorCat["factor-catalog/<br/>YAML + JSON Schema"]
        Deploy["deploy/<br/>docker-compose + observability + 5 份核心文档"]
    end

    subgraph PyRepo["🐍 Python 仓 (~/PycharmProjects/QuantumTrade)"]
        direction TB
        UvWs["uv workspace<br/>qt-common / qt-llm-gateway<br/>qt-factor-py / qt-ai-inference / qt-backtest"]
    end

    subgraph FeRepo["🌐 前端仓 (~/WebstormProjects/QuantumTrade)"]
        direction TB
        Vue["Vue3 + Vite + Element Plus<br/>5 views + DisclaimerBanner"]
    end

    Contracts -. "QT_CONTRACTS_DIR 引用" .-> UvWs
    FactorCat -. "QT_FACTOR_CATALOG_DIR 引用" .-> UvWs
    Contracts -. "openapi 同源生成 types" .-> Vue
    Reactor -. "/api/* 路由到下游" .-> Vue
    UvWs -. "HTTP/gRPC 推理调用" .-> Reactor
```

> 跨仓共享资源**全部**集中在 Java 主仓，Python / 前端通过环境变量或 vite proxy 引用，**只有一份事实源**。

---

### 图 2：顶层架构（端到端分层视图）

```mermaid
flowchart LR
    subgraph DS["数据源 (外部)"]
        Q[行情 AKShare/Tushare]
        N[新闻 / 研报 / 公告]
        S[龙虎榜 / 北向 / 融资融券]
    end

    subgraph Ingest["L2 采集层 (JVM)"]
        I1[qt-intel-ingest-service]
        I2[qt-market-data-service]
    end

    subgraph Stream["L2 流式"]
        K[("Kafka<br/>market.bar.v1<br/>intel.events.v1<br/>signal.v1")]
    end

    subgraph Compute["L3 计算 / L4 风控"]
        F[qt-factor-service]
        ST[qt-strategy-service]
        AI["ai-inference<br/>Python FastAPI"]
        AIB[qt-ai-inference-bridge]
        RK[qt-risk-service]
    end

    subgraph Storage["L2/L3 存储"]
        CK[("ClickHouse<br/>行情 + 因子时序")]
        DB[("MySQL<br/>信号 + 审计")]
        OS[("MinIO<br/>报告 + 模型")]
        R[("Redis<br/>缓存 + 限频")]
    end

    subgraph FE["L5 应用 / 展示"]
        GW[qt-platform-gateway]
        BFF[qt-web-console-bff]
        WEB[Vue3 控制台]
    end

    subgraph Obs["L6 可观测"]
        P[Prometheus]
        G[Grafana]
        L[Loki]
    end

    DS --> Ingest --> K
    Ingest --> CK
    Ingest --> OS
    K --> F --> ST
    K --> RK
    F --> CK
    F --> R
    ST --> AIB --> AI
    ST --> RK
    RK --> DB
    WEB --> GW --> BFF
    BFF --> ST
    BFF --> F
    BFF --> RK
    Compute -. metrics/logs .-> Obs
    Ingest -. metrics/logs .-> Obs
    FE -. metrics/logs .-> Obs
```

---

### 图 3：端到端信号生成时序（一条 K 线 → 一条候选信号）

```mermaid
sequenceDiagram
    autonumber
    participant MD as qt-market-data-service<br/>(3081)
    participant K as Kafka<br/>market.bar.v1
    participant F as qt-factor-service<br/>(3082)
    participant CK as ClickHouse
    participant ST as qt-strategy-service<br/>(3084)
    participant AIB as qt-ai-inference-bridge
    participant AI as ai-inference (Py)<br/>(4080)
    participant RK as qt-risk-service<br/>(3083)
    participant DB as MySQL<br/>t_signal
    participant GW as qt-platform-gateway<br/>(3080)
    participant WEB as Vue3 控制台<br/>(5173)

    MD->>K: 1. 收盘后 push K 线 (传 traceId+asOf)
    F->>K: 2. consume + 按 asOf 计算因子 (PIT 校验)
    F->>CK: 3. 落 factor_value (分区 by 月)
    ST->>F: 4. 拉取因子向量 (HTTP/gRPC)
    F-->>ST: 因子值列表 (Decimal)
    ST->>AIB: 5. 触发推理 Predict(asOf, factors)
    AIB->>AI: 6. HTTP /predict (200ms 预算)
    AI-->>AIB: probability + confidence + contributions
    AIB-->>ST: 推理结果 (模型版本回传)
    ST->>RK: 7. 候选过滤 (黑名单/涨跌停/合规话术)
    RK-->>ST: 通过 / 拦截 + 风险等级
    ST->>DB: 8. 落 t_signal (强制 disclaimer 字段非空)
    ST->>K: 9. push signal.v1 (供推送服务订阅)
    Note over WEB,GW: 用户打开页面 →
    WEB->>GW: 10. GET /api/signal/signals (X-Trace-Id)
    GW->>ST: 11. 路由转发
    ST-->>WEB: 候选列表 + disclaimer
```

**关键约束**：步骤 1-9 全链路串同一个 `traceId`；任何环节读 `> asOf` 数据立即抛 `FACTOR_PIT_VIOLATION`。

---

### 图 4：跨进程 / 跨语言调用拓扑

#### 4.1 调用关系图

```mermaid
flowchart TB
    Browser["🌐 浏览器<br/>Vue3 / 5173"]

    subgraph JvmLayer["JVM 进程层"]
        GW["qt-platform-gateway<br/>3080 / WebFlux"]
        MD["qt-market-data<br/>3081"]
        FA["qt-factor<br/>3082"]
        RK["qt-risk<br/>3083"]
        ST["qt-strategy<br/>3084"]
        AIB["qt-ai-inference-bridge<br/>(in-jvm lib)"]
    end

    subgraph PyLayer["Python 进程层"]
        AI["ai-inference<br/>FastAPI / 4080"]
    end

    subgraph InfraLayer["基础设施 (Docker)"]
        K[(Kafka :9092)]
        Rd[(Redis :6379)]
        DB[(MySQL :3307)]
        CK[(ClickHouse :8123)]
        OS[(MinIO :9000)]
    end

    subgraph ObsLayer["可观测 (Docker)"]
        Prom[(Prometheus :9090)]
        Loki[(Loki :3100)]
        Graf[(Grafana :3001)]
    end

    Browser -- HTTP/JSON<br/>X-Trace-Id --> GW
    GW -- HTTP<br/>StripPrefix=2 --> MD
    GW -- HTTP --> FA
    GW -- HTTP --> RK
    GW -- HTTP --> ST

    ST -- HTTP<br/>因子查询 --> FA
    ST -- in-jvm call --> AIB
    AIB -- HTTP<br/>/predict --> AI
    ST -- HTTP<br/>合规/限额 --> RK

    MD -- Producer<br/>market.bar.v1 --> K
    FA -- Consumer --> K
    ST -- Producer<br/>signal.v1 --> K

    JvmLayer -- Lettuce<br/>缓存/锁 --> Rd
    JvmLayer -- JDBC<br/>HikariCP --> DB
    JvmLayer -- HTTP/TCP --> CK
    JvmLayer -- S3 SDK --> OS

    JvmLayer -. /actuator/prometheus<br/>scrape .-> Prom
    PyLayer -. /metrics<br/>scrape .-> Prom
    JvmLayer -. logback file<br/>→ promtail .-> Loki
    Graf -. query .-> Prom
    Graf -. query .-> Loki
```

#### 4.2 调用矩阵（精确说明：协议 / 同步异步 / SLA）

| 调用方 | 被调用方 | 协议 | 同步/异步 | 超时预算 | 重试 | 用途 |
|---|---|---|---|---|---|---|
| 浏览器 (5173) | qt-platform-gateway (3080) | HTTP/REST | 同步 | 8s (axios) | 0 | 所有业务接口 `/api/*` |
| qt-platform-gateway | qt-market-data-service (3081) | HTTP | 同步 | 5s | 0 | 路由 `/api/market/**` |
| qt-platform-gateway | qt-factor-service (3082) | HTTP | 同步 | 5s | 0 | 路由 `/api/factor/**` |
| qt-platform-gateway | qt-risk-service (3083) | HTTP | 同步 | 5s | 0 | 路由 `/api/risk/**` |
| qt-platform-gateway | qt-strategy-service (3084) | HTTP | 同步 | 5s | 0 | 路由 `/api/strategy/**` |
| qt-strategy-service | qt-factor-service | HTTP（MVP gRPC） | 同步 | 200ms | 1 | 拉因子向量 |
| qt-strategy-service | qt-ai-inference-bridge | in-jvm call | 同步 | - | - | 触发推理 |
| qt-ai-inference-bridge | ai-inference (Py 4080) | HTTP（MVP gRPC） | 同步 | 200ms | 1 + 熔断 | `/predict` |
| qt-strategy-service | qt-risk-service | HTTP | 同步 | 300ms | 0 | 候选过滤 + 合规校验 |
| qt-market-data-service | Kafka | Producer | **异步** | 30s (kafka send) | 内置 | topic `market.bar.v1` |
| qt-intel-ingest-service | Kafka | Producer | **异步** | 30s | 内置 | topic `intel.events.v1` |
| qt-factor-service | Kafka | Consumer | **异步** | - | at-least-once | 订阅行情触发计算 |
| qt-strategy-service | Kafka | Producer | **异步** | 30s | 内置 | topic `signal.v1` |
| qt-signal-dispatch-service | Kafka | Consumer | **异步** | - | at-least-once | 订阅信号推送 |
| 各服务 | Redis | RESP (Lettuce) | 同步 | 100ms | 1 | 缓存 / 限频 / 分布式锁 |
| 各服务 | MySQL | JDBC (HikariCP) | 同步 | 3s (default) | 0 | 信号 / 审计 / 配置 |
| qt-market-data / qt-factor | ClickHouse | HTTP 8123 | 同步 | 10s | 1 | 行情 + 因子时序 |
| qt-backtest-service | MinIO | S3 SDK | 同步 | 30s | 内置 | 回测报告 + 模型工件 |
| Prometheus | 所有 Java :308x | HTTP `/actuator/prometheus` | scrape | 15s | - | 指标采集 |
| Prometheus | ai-inference :4080 | HTTP `/metrics` | scrape | 30s | - | 指标采集（MVP 阶段加 instrumentator） |
| Promtail | 日志文件 | file tail | 异步 | - | - | 推送 Loki |

> **L = LiveTradingGuard 拒绝**：所有实盘下单调用在启动期就被 `MockOrderGateway` 拒绝，详见 `qt-risk-service` 的 `RiskServiceApplicationTests` 4 个 fail-fast 场景。

---

### 图 5：部署拓扑（IDE / 容器 / 浏览器边界）

```mermaid
flowchart LR
    subgraph Host["🖥️ 开发机 (Mac/Linux, 127.0.0.1)"]
        direction TB

        subgraph Browser["浏览器"]
            Page["http://localhost:5173<br/>Vue3 控制台"]
        end

        subgraph LocalProcess["本机进程 (IDE / mvn / uv)"]
            direction TB
            G[":3080 qt-platform-gateway"]
            M[":3081 qt-market-data-service"]
            FF[":3082 qt-factor-service"]
            RR[":3083 qt-risk-service"]
            SS[":3084 qt-strategy-service"]
            Py[":4080 ai-inference (FastAPI)"]
            Vite[":5173 Vite dev server"]
        end

        subgraph Docker["Docker Compose (deploy/)"]
            direction TB

            subgraph Infra["minimal profile (默认)"]
                Kf[":9092 Kafka KRaft"]
                Rds[":6379 Redis"]
                MyS[":3307 MySQL"]
            end

            subgraph Optional["按需 profile"]
                Ck[":8123 ClickHouse<br/>--profile clickhouse"]
                Mi[":9000 MinIO<br/>--profile minio"]
                Nc[":8848 Nacos<br/>--profile nacos"]
            end

            subgraph Observe["可观测"]
                Pm[":9090 Prometheus"]
                Gf[":3001 Grafana"]
                Lk[":3100 Loki"]
                Pt["Promtail (no host port)"]
            end
        end
    end

    Page -- HTTP --> Vite
    Vite -. /api proxy .-> G
    G --> M
    G --> FF
    G --> RR
    G --> SS
    SS --> Py

    LocalProcess -- TCP --> Kf
    LocalProcess -- TCP --> Rds
    LocalProcess -- JDBC --> MyS

    Pm -- scrape host.docker.internal:308x --> LocalProcess
    Pt -- tail ~/.../.logs/*.log --> Lk
    Gf --> Pm
    Gf --> Lk
```

**边界约定**：
- **基础设施 + 可观测** → Docker 容器（一键 `docker compose up -d`）
- **5 个 Java 服务 + Python AI + 前端** → 本机进程（IDE 启动，便于打断点）
- Docker 容器抓宿主机指标走 `host.docker.internal:host-gateway`（compose 已配置）
- 所有端口仅监听 `127.0.0.1`，避免局域网误用

---

## 文档地图

> **新人 onboarding 顺序**：1 → 2 → 3 → 4，按需阅读 5 / 6。

| 顺序 | 文档 | 路径 | 作用 |
|---|---|---|---|
| 1 | **架构总览** | [`deploy/docs/ARCHITECTURE.md`](deploy/docs/ARCHITECTURE.md) | 知道整体长什么样、分层、数据流、端口、演进路线 |
| 2 | **三端开发指南** | [`deploy/docs/DEVELOPMENT_GUIDE.md`](deploy/docs/DEVELOPMENT_GUIDE.md) | Java / Python / 前端环境、首启、规约、提交前自检、常见踩坑 |
| 3 | **起停 / 部署 / 应急** | [`deploy/docs/OPERATIONS.md`](deploy/docs/OPERATIONS.md) | 服务启停顺序、SLO、告警 Runbook、巡检、Kill Switch |
| 4 | **Docker Compose 速查** | [`deploy/README.md`](deploy/README.md) | 一键起本地基础设施、端口表、排错 |
| 5 | **合规与红线** | [`deploy/docs/COMPLIANCE.md`](deploy/docs/COMPLIANCE.md) | 法定立场、违规词、实盘 fail-fast、Kill Switch、审计 |
| 6 | **数据治理** | [`deploy/docs/DATA_GOVERNANCE.md`](deploy/docs/DATA_GOVERNANCE.md) | PIT 一致性、DQC 6 维度、版本化、存储策略 |

### 子模块 README（按需查阅）

| 资源 | 路径 |
|---|---|
| 跨语言契约规范 | [`contracts/README.md`](contracts/README.md) |
| 因子目录规范（含生命周期状态机） | [`factor-catalog/README.md`](factor-catalog/README.md) |
| qt-intel-ingest-service（占位） | [`qt-intel-ingest-service/README.md`](qt-intel-ingest-service/README.md) |
| qt-ai-inference-bridge（占位） | [`qt-ai-inference-bridge/README.md`](qt-ai-inference-bridge/README.md) |
| qt-backtest-service（占位） | [`qt-backtest-service/README.md`](qt-backtest-service/README.md) |
| qt-signal-dispatch-service（占位） | [`qt-signal-dispatch-service/README.md`](qt-signal-dispatch-service/README.md) |
| qt-web-console-bff（占位） | [`qt-web-console-bff/README.md`](qt-web-console-bff/README.md) |

> `qt-infra-common` / `qt-platform-gateway` / `qt-market-data-service` / `qt-factor-service` / `qt-risk-service` / `qt-strategy-service` 这 6 个实启动模块未单独写 README，关键信息已在 `ARCHITECTURE.md` 第 3-4 节集中说明。

### 其他仓库的入口

- Python：[`~/PycharmProjects/QuantumTrade/README.md`](../../../PycharmProjects/QuantumTrade/README.md)
- 前端：[`~/WebstormProjects/QuantumTrade/README.md`](../../../WebstormProjects/QuantumTrade/README.md)

---

## 5 行版「快速开始」

> 前置：JDK 21 + Maven 3.6.3+ + Docker Desktop + Python 3.11+/uv + Node 20+。
> 详细步骤见 [`deploy/docs/DEVELOPMENT_GUIDE.md`](deploy/docs/DEVELOPMENT_GUIDE.md) 与 [`deploy/README.md`](deploy/README.md)。

### 一键脚本（推荐）

```bash
scripts/qt-up.sh            # 全部启动 (infra + java + python + web)
scripts/qt-status.sh        # 查看所有服务状态
scripts/qt-down.sh          # 全部关闭 (本机进程优雅停 + docker compose down)
```

子集启动：`scripts/qt-up.sh infra | java | python | web`。
日志和 pid 落在 `.runtime/` 下（已在 `.gitignore`）。

### 手工命令（备用 / 调试）

```bash
# 1. 起基础设施
cd deploy && cp env/.env.example env/.env && docker compose --env-file env/.env -f docker-compose.dev.yml up -d

# 2. Java reactor 单测 (全绿后再启服务)
cd .. && mvn -B clean test

# 3. 启动单个 Java 服务 (IDE 或命令行)
mvn -pl qt-market-data-service spring-boot:run     # 端口 3081

# 4. 健康检查
curl http://localhost:3081/actuator/health
```

---

## P0 当前状态

| 阶段 | 状态 | 内容 |
|---|---|---|
| S1 契约 + 因子目录 | ✅ | proto / Avro / OpenAPI / 错误码 yaml + 8 个示例因子 YAML + 校验脚本 |
| S2 Java reactor + qt-infra-common | ✅ | 31 个 infra-common 测试（含 ArchUnit 6 项强制约束） |
| S3 5 实启动服务 + 5 占位 | ✅ | 5 服务可启动 + 11 个集成测试（含实盘 4 个 fail-fast 场景） |
| S4 Python uv workspace | ✅ | 5 个包 + FastAPI 4080 + 30 个测试 |
| S5 前端 Vue3 + 全局 Disclaimer | ✅ | 5 视图 + 全局 disclaimer banner + traceId / 错误码统一处理 |
| S6 Docker Compose + 5 文档 | ✅ | 默认 profile ~2.2GB 即可起；5 份文档 1174 行 |
| **MVP 阶段** | 未开始 | 见 `ARCHITECTURE.md` 第 7 节 Gantt 演进路线 |

---

## 命名约定

| 对象 | 前缀 | 示例 |
|---|---|---|
| Maven `artifactId` | `qt-` | `qt-parent` / `qt-infra-common` / `qt-platform-gateway` |
| 模块目录 | `qt-` | `qt-infra-common/` |
| Java `package` | `com.quantumtrade.*` | `com.quantumtrade.factor.domain` |
| Maven `groupId` | `com.quantumtrade` | 不变 |
| Python 包 | `qt-` / `qt_` | `qt-common` / `qt_common` |
| 跨语言契约目录 | 无 | `contracts/` `factor-catalog/`（中性命名，跨语言共享） |

> 设计：`artifactId` / 模块目录 / Python 包用短前缀 `qt-` 体现品牌简称；Java 包 / Maven groupId 保留完整品牌 `com.quantumtrade`。两者互补，不重复。

---

## 重要红线

> 详细清单见 [`deploy/docs/COMPLIANCE.md`](deploy/docs/COMPLIANCE.md)。

- 业务代码禁用 `LocalDateTime.now()` / `double` 字段 / `java.util.Date`（ArchUnit 强制）
- 实盘下单接口默认关闭 + 启动期 fail-fast
- 所有 API 响应必含 `disclaimer`（API schema 强制非空）
- 文案禁止「推荐 / 买入 / 卖出 / 全仓 / 梭哈 / 保证收益」等 12 个违规词
- 因子计算禁止读 `as_of` 之后数据（PIT 一致性）
- LLM 输出不得直接转交易信号，必须经 strategy + risk

---

## License

内部研发使用，未公开发布前请勿外传。
