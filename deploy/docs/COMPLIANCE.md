# 合规与红线 — QuantumTrade

> 本平台输出**不构成投资建议**，决策与风险由使用者自行承担。本文是合规红线集中说明，**任何代码 / 文案 / 接口变更前必须先核对本文**。

## 1. 法定立场

### 1.1 角色定位

- 本平台是「**辅助研究工具**」，**非投资顾问 / 非荐股平台 / 非交易撮合平台**
- 不发布买卖指令、不签署投顾合同、不收取投资咨询费
- 不公开向不特定对象提供投资建议（避免触及证券投资顾问业务红线）

### 1.2 表述红线

| 禁止 | 替代 |
|---|---|
| 推荐 / 荐股 | 候选 / 关注 |
| 买入 / 卖出 | 观察 / 评估 |
| 强烈推荐 / 立即买入 | 概率较高的候选 |
| 全仓 / 梭哈 | 仓位评估 |
| 保证收益 / 稳赚 / 包赚 / 无风险 | 概率与置信度 / 风险评估 |

技术实现：

- `qt-infra-common.ComplianceWordingValidator` (Java) + `qt_common.compliance` (Python) 同源
- 12 个违规词清单（append-only）：`推荐 / 荐股 / 买入 / 卖出 / 强烈推荐 / 立即买入 / 全仓 / 梭哈 / 保证收益 / 稳赚 / 包赚 / 无风险`
- 任何对外输出（API 响应 / LLM 输出 / 推送）必须经 `require_compliant(text)`，违规即抛 `ComplianceViolation`

### 1.3 强制免责声明

- 通用：`本平台所有输出仅为辅助研究，不构成投资建议；历史业绩不预示未来表现，决策与风险由使用者自行承担。`
- 回测专属：`历史回测结果不代表未来表现，市场环境变化可能导致策略失效，请理性评估。`
- LLM 输出：`本内容由大模型辅助生成，可能存在错漏，请勿作为投资决策唯一依据。`

强制点：

- API `ApiResponse.disclaimer` schema 强制非空（OpenAPI + Pydantic + Jackson）
- 前端 `DisclaimerBanner` 不可关闭（`:closable="false"`）
- LLM 网关 / 信号推送服务发送前注入

## 2. 实盘下单合规

### 2.1 默认安全态

**实盘下单接口默认关闭**，开启需满足全部条件：

| 条件 | 配置项 | 校验位置 |
|---|---|---|
| 显式开启 | `trading.live-order.enabled=true` | LiveTradingGuard |
| 合规审批人 | `trading.live-order.approved-by=姓名/工号/日期` | LiveTradingGuard |
| 券商密钥引用 | `trading.live-order.broker-key-ref=vault://...` | LiveTradingGuard |
| 替换 Mock 网关 | 提供真实 `OrderGatewayPort` 实现 | LiveTradingGuard |

**任何一项缺失，启动 fail-fast**（参考 `qt-risk-service` 4 个测试用例）。

### 2.2 密钥管理

- **禁止**在配置文件 / 环境变量直接写密钥
- 必须使用 `KMS` / `Vault` 引用（`broker-key-ref` 字段指向密钥 id）
- 密钥引用变更必须经合规审批（审计日志记录）

### 2.3 风控前置

实盘下单必须经过 `qt-risk-service` 校验：

| 校验项 | 默认阈值 |
|---|---|
| 单日单标的累计金额 | ≤ 5w |
| 单日全账户总累计金额 | ≤ 20w |
| 黑名单 / ST / 退市风险标的 | 拒绝 |
| 同 `clientOrderId` 重复 | 拒绝（幂等键） |
| 涨跌停摸板 | 拒绝（保护性策略） |
| 风控熔断打开期间 | 拒绝 |

### 2.4 二次确认

- 任意单笔实盘下单必须有 `approvedBy` 字段（人或自动审批服务名）
- 审计日志记录原值 / 后值 / 时间 / actor / traceId
- 审计日志 **禁止物理删除**

## 3. 信号推送合规

### 3.1 默认渠道

| 渠道 | 默认状态 | 备注 |
|---|---|---|
| Web 控制台 (内部) | 启用 | 内部受控访问 |
| 邮件 | 关闭 | 启用需合规审批 |
| IM (企业微信 / 钉钉) | 关闭 | 启用需合规审批 |
| 短信 | 关闭 | 启用需合规审批 |
| 公开 API（不限对象） | **永久禁止** | 触及荐股红线 |
| 公众号 / 社交媒体 | **永久禁止** | 同上 |

### 3.2 推送内容

- 必须含 `disclaimer`
- 必须经 `ComplianceWordingValidator` 校验
- 必须含 `signalId + asOf + factor 贡献 + 风险等级 + 风险提示`

## 4. 数据合规

### 4.1 用户数据

- **禁止存储用户证券账户密码 / 资金账户密钥**
- 用户身份用 `accountRef`（hash + 后端映射）
- 用户行为日志最小化采集（仅留排障必要字段）

### 4.2 第三方数据

- 数据源许可范围必须显式声明（AKShare / Tushare / 各新闻源各自的 ToS）
- 爬虫遵守 `robots.txt` 与目标站点的访问频率限制
- 商业数据源（如 Wind）严禁未授权使用
- 数据再分发必须取得授权

### 4.3 个人隐私

- 不采集 / 不存储 PII（个人身份信息）
- 错误日志中如出现可识别信息（如用户姓名），必须脱敏

## 5. LLM 合规

### 5.1 输出红线

- LLM 输出**禁止直接转交易信号**，必须经 qt-strategy-service + qt-risk-service
- LLM 输出**禁止用作唯一决策依据**
- LLM 文案必经 `require_compliant`
- LLM 输出必带 `LLM_DISCLAIMER`

### 5.2 Prompt 与模型

- Prompt 必须版本化（`prompt_id + version`）
- 模型必须版本化（`model_id + version`）
- 任何 Prompt / 模型变更必须经 PR review + 回测验证

### 5.3 成本与配额

- LLM 调用必须有租户 / 用户级 quota
- 单次调用必须有超时（默认 5s）
- 失败必须有规则兜底（不允许 LLM 不可用阻断业务）

## 6. 审计与留痕

### 6.1 必须审计的动作

- 配置变更（任意 `application.yml` / 配置中心变更）
- 实盘开关变更（`trading.live-order.enabled` 翻转）
- 模型 / 策略 / Prompt 上线下线
- 黑白名单变更
- 用户密钥引用变更

### 6.2 审计存储

- 表：`t_audit_log`（MySQL，**禁止物理删除**）
- 字段：`trace_id / actor / action / target / before_snapshot / after_snapshot / result / detail / created_at`
- 留存：永久；MVP 阶段按月归档到 MinIO

### 6.3 合规告警（Prometheus）

| 告警 | 触发 | 严重度 |
|---|---|---|
| `LiveOrderEnabled` | `qt_live_order_enabled == 1` | critical |
| `FactorPitViolation` | `increase(qt_factor_pit_violation_total[5m]) > 0` | critical |
| `ComplianceWordingViolation` | `increase(qt_compliance_wording_violation_total[5m]) > 0` | warning |

详见 `deploy/observability/prometheus/alerts.yml`。

## 7. 法律与监管参考

- 《证券投资顾问业务暂行规定》
- 《关于规范证券公司证券投资顾问业务的有关规定》
- 《证券基金经营机构信息技术管理办法》
- 《个人信息保护法》
- 《网络安全法》
- 《数据安全法》

> 本文为工程视角的合规红线汇总，**不能替代法律意见**；正式发布前请咨询专业法律顾问。

## 8. 合规检查清单（必跑）

### 8.1 上线前

- [ ] 接口响应包含 `disclaimer`
- [ ] 前端 `DisclaimerBanner` 不可关闭
- [ ] 实盘下单接口默认关闭
- [ ] 违规词清单已加载且生效
- [ ] 审计日志开关已启用
- [ ] LLM 输出经 `require_compliant`

### 8.2 变更时

- [ ] 是否触及法定合规边界？（实盘开关 / 公开推送 / 收费）
- [ ] 是否需要二次审批？
- [ ] 是否影响审计字段？
- [ ] 是否影响已发布契约的向前兼容？

### 8.3 应急时

- [ ] 信号 / 文案是否违规？立即调用 kill switch（停止推送）
- [ ] 是否触发数据泄漏 / 监管侧关注？
- [ ] 审计链路是否完整？

## 9. Kill Switch

- **信号推送总开关**：`signal-dispatch.global.enabled=false` → 立即停止所有渠道
- **实盘下单总开关**：`trading.live-order.enabled=false` → 启动 fail-fast
- **LLM 总开关**：`llm.gateway.enabled=false` → 立即降级到规则模板

任意 kill switch 翻转必须留下审计记录（`t_audit_log.action=KILL_SWITCH_TOGGLE`）。
