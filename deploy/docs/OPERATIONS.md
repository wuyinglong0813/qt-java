# 运维手册 — 起停 / 部署 / 监控 / 应急

> 本文档面向开发期本机环境与 MVP 阶段的轻量化生产部署；正式生产请单独沉淀「生产运行手册」。

## 1. 起停

### 1.1 基础设施

```bash
cd ~/IdeaProjects/wutest/QuantumTrade/deploy

# 起最小集（kafka/redis/mysql/prom/grafana/loki/promtail）
docker compose --env-file env/.env -f docker-compose.dev.yml up -d

# 起完整集（含 clickhouse/minio/nacos）
docker compose --env-file env/.env -f docker-compose.dev.yml \
  --profile clickhouse --profile minio --profile nacos up -d

# 停（保留数据卷）
docker compose -f docker-compose.dev.yml down

# 完整清理（含数据卷！）
docker compose -f docker-compose.dev.yml down -v
```

### 1.2 应用层

| 应用 | 启动 | 健康检查 |
|---|---|---|
| qt-platform-gateway | `mvn -pl qt-platform-gateway spring-boot:run` | `curl localhost:3080/actuator/health` |
| qt-market-data-service | `mvn -pl qt-market-data-service spring-boot:run` | `curl localhost:3081/actuator/health` |
| qt-factor-service | `mvn -pl qt-factor-service spring-boot:run` | `curl localhost:3082/actuator/health` |
| qt-risk-service | `mvn -pl qt-risk-service spring-boot:run` | `curl localhost:3083/actuator/health` |
| qt-strategy-service | `mvn -pl qt-strategy-service spring-boot:run` | `curl localhost:3084/actuator/health` |
| ai-inference (Python) | `cd ~/PycharmProjects/QuantumTrade && uv run qt-ai-inference` | `curl localhost:4080/health` |
| Web | `cd ~/WebstormProjects/QuantumTrade && npm run dev` | 浏览器 `http://localhost:5173` |

### 1.3 启动顺序约定（强）

1. **基础设施先就绪**（Kafka / Redis / MySQL 至少 healthy）
2. infra → qt-market-data-service / qt-factor-service / qt-risk-service
3. ai-inference
4. qt-strategy-service（依赖 factor + risk + ai）
5. qt-platform-gateway
6. 前端

> 优雅停机相反顺序：前端 → gateway → strategy → ai → factor/risk/market → infra。

## 2. 健康检查与就绪检查

### 2.1 Spring Boot Actuator

- `/actuator/health` → liveness + readiness（包含 DB / Kafka / Redis ping）
- `/actuator/prometheus` → 指标
- `/actuator/info` → build 元数据（git-commit / build-time）

### 2.2 FastAPI

- `/health` → 包含 `status / modelId / modelVersion / disclaimer / traceId`

### 2.3 自定义业务健康

| 业务健康 | 触发 |
|---|---|
| `factor-catalog` 加载失败 | qt-factor-service 启动 fail-fast |
| `live-order.enabled=true` 但缺审批 | qt-risk-service 启动 fail-fast |
| `disclaimer` 配置缺失 | API 启动期校验失败 |

## 3. 可观测面板

### 3.1 Grafana

- 访问：`http://localhost:3001`（admin / admin）
- 默认仪表板：`QuantumTrade / JVM Overview`（自动 provisioning）
- 数据源：Prometheus + Loki（自动 provisioning）

### 3.2 Prometheus

- 访问：`http://localhost:9090`
- 检查 scrape：`http://localhost:9090/targets`
- 告警规则：`http://localhost:9090/rules`
- 触发的告警：`http://localhost:9090/alerts`

### 3.3 Loki

- 通过 Grafana Explore → 选 Loki datasource 查询
- LogQL 示例：
  - `{job="quantumtrade"} |= "ERROR"` 查所有 ERROR
  - `{job="quantumtrade", traceId="abc123"}` 按 traceId 查链路
  - `{job="quantumtrade", logger=~".*risk.*"}` 按 logger 过滤

## 4. 关键 SLO

| SLO | 目标 | 测量 |
|---|---|---|
| 服务可用性 | 99.5% (P0) / 99.9% (生产) | `up == 1` 比例 |
| HTTP P95 延迟 | < 200ms（业务接口） | `histogram_quantile(0.95, ...)` |
| HTTP 5xx 错误率 | < 0.5% | `rate(http_server_requests_seconds_count{status=~"5.."}[5m])` |
| GC P95 暂停 | < 500ms | `histogram_quantile(0.95, jvm_gc_pause_seconds_bucket)` |
| 信号生成端到端延迟 | 收盘后 5 分钟内出齐 | 业务自定义指标 |
| 因子计算 P95 | < 50ms / 单个 / 单标的 | 业务自定义指标 |
| 模型推理 P95 | < 200ms / 批量 100 | 业务自定义指标 |

## 5. 关键告警与处置 Runbook

### 5.1 `ServiceDown` (critical)

| 排查 | 处置 |
|---|---|
| `curl /actuator/health` 是否通 | 不通：看进程是否存活 |
| 进程 OOM？ | 看 dmesg / k8s 事件 |
| Kafka / DB 不通？ | 先恢复基础设施 |
| 应用 Bug？ | 回滚到上一个稳定 tag |

### 5.2 `LiveOrderEnabled` (critical, compliance)

**第一优先级处置**：

1. 立即确认是否经合规审批（查 `t_audit_log` 中 `action=LIVE_TRADE_TOGGLE` 最新记录）
2. 如未经审批：立即翻转 `trading.live-order.enabled=false`（重启 qt-risk-service）
3. 检查最近 15 分钟内是否有真实下单（查 `t_order` 表）
4. 若有未授权下单：触发 kill switch + 通知合规

### 5.3 `FactorPitViolation` (critical, data-quality)

1. 立即查日志：`{traceId=...} |= "FACTOR_PIT_VIOLATION"`
2. 定位违规因子（`factor_id + factor_version`）
3. 临时下线该因子（qt-factor-service 配置 `factor.disabled-list`）
4. 修复因子代码 + 单测覆盖
5. 检查最近 N 个交易日的回测 / 信号是否受污染（必要时回滚）

### 5.4 `ComplianceWordingViolation` (warning, compliance)

1. 定位文案来源（API 响应 / LLM 输出 / 推送）
2. 立即停止该渠道推送
3. 排查违规词是否来自外部输入或内部模板
4. 修复后回归测试

### 5.5 `HighHttp5xxRate` (critical)

1. 看 Grafana → 哪个 service / 哪个 endpoint
2. 看对应 Loki 日志中的 stack trace
3. 看 traceId 串起来的下游调用是否异常
4. 判断是 Bug 还是依赖问题（DB / Kafka / 外部 API）
5. 决策：限流 / 熔断 / 回滚

## 6. 部署模式

### 6.1 P0 阶段：单机开发

- 1 台 Mac/Linux 跑全栈
- compose 起基础设施 + IDE 起应用
- 适合：开发联调、单元测试、原型验证

### 6.2 MVP 阶段：单机轻量化生产

- 1-2 台云服务器
- compose 起全部（基础设施 + 应用容器化）
- 加 nginx 反代 + HTTPS
- 加备份脚本（MySQL mysqldump / ClickHouse backup / MinIO sync）

### 6.3 增强阶段：K8s 集群

- 微服务化（按需拆 namespace）
- helm chart 管理
- ArgoCD GitOps
- service mesh（Istio / Linkerd）

## 7. 备份与恢复

### 7.1 备份对象

| 对象 | 频率 | 工具 |
|---|---|---|
| MySQL（`quantumtrade`） | 每日 | `mysqldump` → MinIO |
| MySQL（`t_audit_log`） | **实时 binlog 备份** | canal → MinIO + 加密 |
| ClickHouse | 每日 | `clickhouse-backup` |
| MinIO | 每周 | `mc mirror` 到异地桶 |
| 配置文件 | 每次变更 | Git + 配置中心快照 |
| 模型工件 | 每次训练 | MLflow + MinIO（不可变） |

### 7.2 恢复演练

- 每季度做一次完整恢复演练
- 演练时间记录到 `t_audit_log`（`action=DR_DRILL`）
- 关键 RPO ≤ 24h，RTO ≤ 2h

## 8. 灰度发布

### 8.1 因子 / 模型 / 策略

- shadow（影子运行，不入策略链）
- gray（按行业 / 账户分组，5%-20%-50%-100%）
- online（全量）
- deprecated（保留 6m 后下线）

### 8.2 服务版本

- 每次合 main 自动构建带 `git-commit` 的镜像
- tag `vX.Y.Z` 触发 release pipeline
- 生产采用 rolling update（K8s）/ blue-green（VM）

## 9. 应急联系

> P0 阶段为单人开发，本节占位；MVP 起补 OnCall 表。

| 事件类型 | 处理人 | 升级路径 |
|---|---|---|
| 合规告警 | 合规负责人 | 立即升级到管理层 |
| 数据质量 | 数据 / 风控 | 4h 内升级 |
| 性能事件 | 后端 / SRE | 1h 内升级 |
| 模型异常 | 算法 | 4h 内升级 |

## 10. 巡检清单（每周）

- [ ] Grafana 仪表板正常打开 + 数据连续
- [ ] Prometheus alerts 无未处置项
- [ ] MySQL 慢查询数 < 阈值
- [ ] ClickHouse 表行数与上周对比合理
- [ ] Kafka consumer lag 无堆积
- [ ] Redis 内存占用 < 70%
- [ ] 磁盘 < 70%（重点：ClickHouse / Loki / MinIO）
- [ ] 备份脚本上周成功记录齐全
- [ ] `t_audit_log` 异常动作复核
- [ ] 实盘开关状态确认 = false（除非已审批开启）

## 11. 紧急 Kill Switch

| 开关 | 配置 | 效果 |
|---|---|---|
| 信号推送 | `signal-dispatch.global.enabled=false` | 所有渠道立刻停推 |
| 实盘下单 | `trading.live-order.enabled=false` | 启动 fail-fast |
| LLM 调用 | `llm.gateway.enabled=false` | 立即降级规则兜底 |
| 策略链 | `strategy.chain.enabled=false` | 停止产生新候选 |
| 因子计算 | `factor.compute.enabled=false` | 仅查询历史，不算新值 |

切换 Kill Switch 必须留下审计记录（`t_audit_log.action=KILL_SWITCH_TOGGLE`）。
