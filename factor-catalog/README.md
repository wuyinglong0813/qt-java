# QuantumTrade Factor Catalog

因子注册中心的**单一可信源**。每个因子一份 YAML，启动时由 `factor-service`（Java）与 `factor_py`（Python）加载到内存注册中心，运行时按 `factor_id + version` 唯一定位。

## 设计原则

1. **因子是一等公民**：与模型 / 策略版本独立，可独立演进、独立灰度。
2. **PIT 安全**：所有因子必须声明 `pit_safe: true`，否则不允许进入 `online` 状态。
3. **经济意义优先**：纯数据挖掘无金融逻辑的因子不接收；`description` 必须解释清楚因子的金融含义。
4. **生命周期管控**：`draft → shadow → gray → online → deprecated`，状态变更走 PR review 并归档评估报告。

## 元数据 schema

详见 `schema/factor.schema.json`。关键字段：

| 字段 | 必填 | 说明 |
|---|---|---|
| `id` | 是 | 蛇形命名，全局唯一 |
| `version` | 是 | 语义化版本，breaking 变更必须升 major |
| `category` | 是 | `price_volume` / `technical` / `fundamental` / `money_flow` / `sentiment` / `event` / `alternative` |
| `description` | 是 | 必须解释金融逻辑，不少于 30 字 |
| `owner` | 是 | 责任人 |
| `status` | 是 | `draft` / `shadow` / `gray` / `online` / `deprecated` |
| `inputs` | 是 | 依赖的数据源 / 上游因子 + 字段 |
| `window` | 是 | 计算窗口（如 `20d` / `60m`） |
| `refresh_freq` | 是 | `tick` / `1m` / `5m` / `daily` / `event_driven` |
| `compute_cost` | 是 | `low` / `medium` / `high`，调度优先级用 |
| `pit_safe` | 是 | 是否点对时正确 |
| `null_policy` | 是 | 缺失值策略：`drop` / `zero` / `forward_fill` / `median` 等 |
| `economic_logic` | 是 | 金融逻辑说明，独立段落便于 review |
| `evaluation` | 否（上线必填） | IC / Rank IC / IC_IR / 衰减曲线 |
| `created_at` / `updated_at` / `deprecated_at` | 是 / 是 / 否 | 生命周期时间 |

## 跨端使用

| 端 | 读取方式 |
|---|---|
| Java（`factor-service`） | 启动时扫描 `factor-catalog/factors/**/*.yaml`，注册到 `FactorRegistry`，按 `id + version` 暴露 |
| Python（`factor_py`） | 通过环境变量 `QT_FACTOR_CATALOG_DIR` 加载，注册到 `BaseFactor.registry` |
| 前端 | 通过 `factor-service` 的 REST 接口拉取目录，不直接读 YAML |

## 校验

```bash
cd factor-catalog
python scripts/validate_factors.py
```

校验内容：
- 所有 YAML 符合 JSON Schema
- `id` 在所有文件中全局唯一
- `pit_safe = true` 是 online 状态的硬约束
- `inputs.depends_on` 中引用的上游因子必须存在
- `online` 状态必须有 `evaluation` 字段

## 因子生命周期变更流程

1. `draft`：提 PR 加 YAML，CI 校验通过即合并。
2. `shadow`：与线上并行计算但不进策略，最少跑 5 个交易日，附 IC / Rank IC 报告。
3. `gray`：接入指定灰度策略，小流量验证最少 5 个交易日。
4. `online`：评估指标达标后晋升，需 owner + 平台负责人双签。
5. `deprecated`：保留计算 1 个版本周期再下线，避免依赖该因子的模型/策略立即失效。

## 免责声明

因子库的所有产出仅用于辅助研究，不构成投资建议。
