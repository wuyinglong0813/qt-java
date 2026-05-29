# 数据治理 — PIT / DQC / 版本化

> 量化场景的数据治理优先级 **高于** 算法。本文件覆盖：PIT 一致性、数据质量监控、版本化（数据 / 因子 / 模型 / 策略）、合规留痕。

## 1. PIT (Point-In-Time) 一致性

### 1.1 定义

**PIT 一致性**：在时点 `T` 做出的决策（因子计算 / 模型推理 / 策略选股），仅能使用「在 `T` 时刻**可观测**」的数据。

> **关键区分**：「事件发生时间」≠「事件可观测时间」。
> 例：上市公司年报截止 12-31，但通常 3-4 月才披露 → `occurEpochMs=12-31`，`observableEpochMs=3-4 月披露时刻`。
> **决策必须用 `observableEpochMs`**，否则就是「未来函数」。

### 1.2 强约束

| 红线 | 实现 |
|---|---|
| 因子接口必须接收 `as_of` | Java `FactorComputer.compute(asOf, ...)` / Python `BaseFactor.compute(as_of, ...)` |
| 策略接口必须接收 `as_of` | Java `Strategy.apply(asOf, ...)` |
| Python 因子首行必须 `assert_no_future(...)` | `qt_factor_py.pit.assert_no_future` |
| Avro schema 显式区分 `occurEpochMs` 与 `observableEpochMs` | `contracts/avro/IntelEventV1.avsc` |
| 启动期不允许使用 `LocalDateTime.now()` 写业务逻辑 | ArchUnit `forbidLocalDateTimeNow` 强制 |

### 1.3 PIT 违反检测

| 层 | 触发条件 | 处置 |
|---|---|---|
| Python 因子运行期 | `assert_no_future` 发现未来时间戳 | 抛 `PitViolation` (错误码 `FACTOR_PIT_VIOLATION`)；阻断 |
| 回测期 CI 抽样校验 | 同一历史 `as_of` 用不同时间窗口跑回测，结果应一致 | 不一致即视为数据泄漏，CI 失败 |
| 监控指标 | `qt_factor_pit_violation_total > 0` | Prometheus alert `FactorPitViolation`（severity=critical） |

### 1.4 复权与停牌

A 股特有数据陷阱：

| 场景 | 处理 |
|---|---|
| 除权除息 | **存储非复权价 + 单独保存复权因子**；回测计算时按需复权 |
| 停牌 | `suspended=true`；回测撮合直接跳过；因子计算用最后有效价 |
| 涨跌停摸板 | 默认成交概率 = 0（买入摸涨停不成 / 卖出摸跌停不成） |
| ST / *ST | 必须显式打标；策略默认黑名单 |
| 新股次新股 | 上市 <60 日默认黑名单（可配置） |
| T+1 | 当日买入次日才可卖；撮合层强约束 |
| 最小变动价位 | 主板 0.01 / 科创板 0.01 / B 股 0.001；滑点不得低于此 |

## 2. 数据质量监控（DQC）

### 2.1 维度

| 维度 | 指标 | 阈值（开发期） |
|---|---|---|
| 完整性 | K 线缺口（trading day 维度） | 单日缺口 > 5% 报警 |
| 及时性 | 行情落库延迟 P95 | T+0 数据 < 5 分钟 |
| 一致性 | 同一标的多源价差 | abs(差) / mid > 0.1% 抽查 |
| 准确性 | 价格 OHLC 关系 | `low <= open,close <= high` 必须满足，否则丢弃 |
| 重复性 | 公告 / 新闻去重命中率 | 去重命中 > 30% 抽查 dedupHash 逻辑 |
| 时序性 | `observableEpochMs` 单调 | 同 source 同 type 内必须单调 |

### 2.2 DQC 事件结构

```yaml
event:
  category: COMPLETENESS | TIMELINESS | CONSISTENCY | ACCURACY | DUPLICATE
  severity: INFO | WARN | ERROR | FATAL
  source: AKShare / Tushare / news-crawler-xxx
  symbol: 600519
  detail: "20D K 线缺 2 个交易日"
  detected_at_epoch_ms: 1748137800000
  trace_id: ...
```

DQC 事件写入 Kafka topic `data.quality.events.v1`，对应错误码 `MARKET_BAR_GAP_DETECTED` 等。

### 2.3 处置原则

- 数据问题先标注后处理：宁可降级使用、不可静默掩盖
- 任何字段缺失统一走 `null_policy`（drop / fill_zero / ffill / fail）
- 数据修复必须留痕（修复日志 + 修复 SQL）

## 3. 版本化

### 3.1 必须版本化的对象

| 对象 | 版本字段 | 存储 |
|---|---|---|
| 因子 | `factor.id + factor.version` (语义化) | `factor-catalog/**/*.yaml` + ClickHouse 列 |
| 模型 | `model.id + model.version` + 数据快照哈希 | MLflow + MinIO 工件 |
| 策略 | `strategy.id + strategy.version` | 配置中心 + Git tag |
| Prompt（LLM） | `prompt.id + prompt.version` | `qt_llm_gateway.PromptRegistry` |
| Avro schema | `schemaVersion` 整数 + Schema Registry | Avro schema_id |
| API | OpenAPI `version` + breaking 升 major | `contracts/openapi/*` |

### 3.2 版本演进规约（append-only）

- **字段只能追加，禁止删除 / 重命名**
- **枚举值只能追加**
- **breaking 变更必须升 major 版本号 + 提供迁移方案**
- **被下游使用过的版本最少保留 6 个月**

### 3.3 因子生命周期（与 `factor-catalog/README.md` 同步）

```mermaid
stateDiagram-v2
    [*] --> draft
    draft --> shadow: PR 合并 + 影子计算
    shadow --> gray: A/B 灰度 + IC 单调
    gray --> online: 评估通过 + Owner 签字
    online --> deprecated: 弃用 (保留 6m)
    deprecated --> [*]: 物理移除
```

| 状态 | 含义 | 是否参与策略 |
|---|---|---|
| draft | 仅设计文档，未实现 | 否 |
| shadow | 实现完成，影子运行（不入策略） | 否 |
| gray | 灰度（部分策略 / 部分行业） | 部分 |
| online | 全量在线，IC 监控正常 | 是 |
| deprecated | 弃用中，被新版本替代 | 否（保留兼容 6m） |

**强约束**：`online` 状态必须满足 `pit_safe: true` 且 `evaluation` 字段非空（JSON Schema `if/then` 强制）。

## 4. 数据存储策略

### 4.1 存储选型

| 数据类别 | 存储 | 理由 |
|---|---|---|
| K 线 / Tick | ClickHouse | 列存 + 高压缩 + 复杂聚合 |
| 因子时序值 | ClickHouse | 同上；按 `(factor_id, factor_version, symbol, as_of)` 主键 |
| 信号 / 审计 | MySQL | 事务 + 业务索引 |
| 原始公告 / 研报 / 模型工件 | MinIO | 大对象 + 不可变 |
| 缓存 / 限频 / 分布式锁 | Redis | 低延迟 |
| 向量检索（事件相似度） | Milvus（profile） | 向量 ANN |

### 4.2 ClickHouse 分区与压缩

- 分区：`PARTITION BY toYYYYMM(as_of)`（月度分区）
- 排序键：`(symbol/factor_id, ..., ts/as_of)`
- 引擎：`ReplacingMergeTree(ingest_at)` 处理重复写入
- 压缩：LZ4 默认（高 CPU 时可换 ZSTD）

### 4.3 历史数据保留

| 类别 | 留存策略 |
|---|---|
| 行情 K 线（日频） | 永久 |
| 行情 Tick | 1 年 |
| 因子值 | 永久 |
| 模型工件 | 永久（含训练数据快照引用） |
| 审计日志 | **永久 + 禁止物理删除** |
| Loki 日志 | 7 天（开发期）/ 30 天（生产） |
| Prometheus 指标 | 15 天（开发期）/ 90 天（生产） |

## 5. 数据血缘

- 每个信号必须能溯源到：
  1. 用到的因子（`factor.id@factor.version` 列表）
  2. 用到的模型（`model.id@model.version`）
  3. 上游数据快照时间窗
  4. 触发的策略（`strategy.id@strategy.version`）
  5. 风控判定结果
  6. traceId（贯穿全链路）

- MVP 阶段引入轻量血缘表 `t_signal_lineage`；后续可对接 OpenLineage / DataHub。

## 6. 检查清单（CI 必跑）

- [ ] Avro / Proto / OpenAPI 契约语法校验
- [ ] factor-catalog YAML schema 校验（`scripts/validate_factors.py`）
- [ ] `online` 状态因子必须 `pit_safe: true`
- [ ] Python / Java 错误码同源
- [ ] ArchUnit：禁止 `now()` / `double` / `java.util.Date`
- [ ] 因子单测：相同输入 + 相同 `as_of` 应产出相同结果（幂等）
- [ ] 回测 CI 抽样验证未来函数

## 7. 演进路线

| 阶段 | 工作项 |
|---|---|
| P0 | 接口与文档齐备；启动期校验；CI 占位 |
| MVP | 完整 DQC 落库 + 告警；MLflow 接入；血缘表 |
| 增强 | OpenLineage 集成；时间旅行查询；Schema 演进自动迁移 |
