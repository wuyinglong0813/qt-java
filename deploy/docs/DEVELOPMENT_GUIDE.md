# 三端开发指南 — Java / Python / 前端

> 本文涵盖：环境准备、首次启动、模块约定、编码规约、提交前自检、常见踩坑。

## 1. 环境准备

| 项 | 要求 |
|---|---|
| OS | macOS / Linux（Windows 用 WSL2） |
| JDK | **Zulu / Temurin 21 LTS**（pom 已锁定 21）|
| Maven | 3.6.3+（pom enforcer 强制） |
| Python | **3.11.x**（uv 自动管理） |
| `uv` | 0.4+（`brew install uv` 或 `pipx install uv`） |
| Node | **20 LTS+**（推荐用 `nvm`） |
| Docker | 24+ + Docker Compose v2 |
| Git | 2.30+ |

### 1.1 JDK 切换

```bash
# Zulu 21 安装后，验证
export JAVA_HOME=/Library/Java/JavaVirtualMachines/zulu-21.jdk/Contents/Home
java -version  # 应显示 21
```

> 强烈建议用 SDKMAN / asdf 管理多 JDK 版本。

### 1.2 Python 切换

```bash
# uv 会自动下载并使用 .python-version 中指定的版本
cd ~/PycharmProjects/QuantumTrade
cat .python-version  # 3.11
uv sync --all-packages
```

### 1.3 Node 切换

```bash
# 本机有多个 node 版本时
nvm use 20
node -v  # v20.x

# 或临时
export PATH="/Users/wuyinglong/.nvm/versions/node/v20.20.2/bin:$PATH"
```

## 2. 仓库布局

```
~/IdeaProjects/wutest/QuantumTrade/   # Java 主仓
├── pom.xml                            # Maven reactor (11 modules)
├── contracts/                         # 跨语言契约（proto / Avro / OpenAPI / 错误码）
├── factor-catalog/                    # 因子目录（YAML + Schema）
├── deploy/                            # docker compose + 可观测 + 文档
├── qt-infra-common/                      # Java starter（Clock/Money/Trace/...）
├── qt-platform-gateway/                  # 3080 (webflux)
├── qt-market-data-service/               # 3081
├── qt-factor-service/                    # 3082
├── qt-risk-service/                      # 3083
├── qt-strategy-service/                  # 3084
└── (5 个占位模块)

~/PycharmProjects/QuantumTrade/        # Python 仓
├── pyproject.toml                     # uv workspace
└── packages/
    ├── common/                        # qt-common
    ├── llm_gateway/                   # qt-llm-gateway
    ├── factor_py/                     # qt-factor-py
    ├── ai_inference/                  # qt-ai-inference (FastAPI 4080)
    └── backtest_py/                   # qt-backtest

~/WebstormProjects/QuantumTrade/       # 前端仓
├── package.json
└── src/
    ├── router/                        # 5 视图
    ├── api/                           # axios + 类型 + 端点
    ├── components/                    # 含全局 DisclaimerBanner
    └── views/
```

> **跨仓引用**：Python / 前端通过环境变量 `QT_CONTRACTS_DIR` / `QT_FACTOR_CATALOG_DIR` 引用 Java 仓内的契约目录。CI / Docker 阶段统一挂载。

## 3. 首次启动顺序

### 3.1 拉镜像 + 启基础设施

```bash
cd ~/IdeaProjects/wutest/QuantumTrade/deploy
cp env/.env.example env/.env
docker compose --env-file env/.env -f docker-compose.dev.yml up -d
docker compose -f docker-compose.dev.yml ps
```

预计 5 分钟内全部 healthy。

### 3.2 启 Java 服务

```bash
cd ~/IdeaProjects/wutest/QuantumTrade
export JAVA_HOME=...  # 21

# 全 reactor 跑测
mvn -B clean test

# 启动 5 个服务（5 个终端 / IDE 5 个 run config）
mvn -pl qt-platform-gateway spring-boot:run
mvn -pl qt-market-data-service spring-boot:run
mvn -pl qt-factor-service spring-boot:run
mvn -pl qt-risk-service spring-boot:run
mvn -pl qt-strategy-service spring-boot:run
```

### 3.3 启 Python AI 推理

```bash
cd ~/PycharmProjects/QuantumTrade
make sync && make test
make serve  # http://localhost:4080/health
```

### 3.4 启前端

```bash
cd ~/WebstormProjects/QuantumTrade
nvm use 20
npm install
npm run dev   # http://localhost:5173
```

## 4. 编码规约

### 4.1 通用红线

| 规约 | 强制方式 |
|---|---|
| 业务代码禁用 `now()` | ArchUnit (Java) / 评审 (Python) |
| 业务字段禁用 `double` / `float` | ArchUnit (Java) / 评审 (Python) |
| 业务字段禁用 `java.util.Date` | ArchUnit (Java) |
| 所有响应必含 `disclaimer` | Schema + 单测 |
| API 接口参数变更 append-only | 评审 + OpenAPI diff |
| Controller 保持薄 | 评审：Controller 不允许出现业务规则 |

### 4.2 Java 规约（详见根 user_rules）

- 包结构：`com.quantumtrade.{module}.{layer}`（layer ∈ controller / service / domain / infrastructure）
- DTO 命名：`*Request` / `*Response` / `*Command` / `*Query` / `*View`
- 异常：抛 `BizException` / `SysException` / `ExternalException`，不要裸抛 `RuntimeException`
- 事务：在 `@Service` 层标 `@Transactional`，不在 Controller 上
- `@Transactional` 自调用失效场景必须经 review
- BigDecimal 一律包装为 `Money` / `Price` / `FactorValue`
- 单测要求：核心业务逻辑覆盖率 ≥ 70%

### 4.3 Python 规约

- 类型注解必填（`from __future__ import annotations` 模块顶部）
- `pydantic v2` 全场景使用，禁止裸 `dict` 作为 API 边界
- ruff + mypy 通过
- 因子 / 模型推理代码禁止 IO（DB / 网络 / 文件）
- 测试用 `pytest`，使用 `pytest.fixture` 注入 Clock

### 4.4 前端规约

- 组合式 API + `<script setup lang="ts">`
- 共用逻辑放 `composables/`
- API 调用必走 `api/client.ts`（自动 traceId / 错误码）
- 任何对外文案必经合规校验（前端不直接渲染外部输入）
- 状态管理用 Pinia，避免裸 ref 跨组件传递

## 5. 提交前自检（必跑）

### 5.1 Java

```bash
cd ~/IdeaProjects/wutest/QuantumTrade
mvn -B clean test
mvn -B verify  # 包含 enforcer + ArchUnit
```

### 5.2 Python

```bash
cd ~/PycharmProjects/QuantumTrade
make sync
make lint
make type
make test
```

### 5.3 前端

```bash
cd ~/WebstormProjects/QuantumTrade
npm run type-check
npm run build
```

### 5.4 契约 / 因子目录

```bash
cd ~/IdeaProjects/wutest/QuantumTrade
python3.10 contracts/scripts/validate_contracts.py
python3.10 factor-catalog/scripts/validate_factors.py
```

## 6. 常见踩坑

| 现象 | 原因 | 处置 |
|---|---|---|
| `mvn clean test` 因 ArchUnit 失败 | 业务代码用了 `LocalDateTime.now()` / `double` 字段 / `java.util.Date` | 改用 `Clock` 注入 / `BigDecimal` / `Instant` |
| `mvn` 报 `release version 21 not supported` | JAVA_HOME 还是 17 | 切到 Zulu 21 |
| `uv sync` 巨慢 | 网络问题 | 走清华镜像：`export UV_INDEX_URL=https://pypi.tuna.tsinghua.edu.cn/simple` |
| `npm install` 失败 | Node 14 | `nvm use 20` |
| 前端启动后 `/api/*` 全 502 | gateway 未启 | 确认 qt-platform-gateway:3080 已起 |
| Grafana 看不到指标 | Prometheus scrape 失败 / 端口 | 浏览器登录 `http://localhost:9090/targets` 检查 |
| Loki 查询无日志 | promtail 未挂日志目录 / 应用未输出文件日志 | 应用配置 logback 输出到 `~/IdeaProjects/wutest/QuantumTrade/.logs/` |
| FastAPI traceId 跨协程丢失 | `contextvars` 在协程切换处被覆盖 | 用 `qt_common.trace.with_trace()` 显式包装 |

## 7. 新增模块 / 接口 / 因子的流程

### 7.1 新增 Java 模块

1. 在根 `pom.xml` 末尾追加 `<module>xxx</module>`
2. 新建 `xxx/pom.xml`（继承 parent）
3. 创建启动类 + `application.yml`（端口 308x 段）
4. 编写单测：context loads + 关键 Bean
5. `mvn -pl xxx test`

### 7.2 新增 API 接口

1. **先改 `contracts/openapi/signal-api.yaml`**，提交 PR review
2. 实现 Controller（不写业务）
3. 实现 Service（业务）
4. 单测 + 集成测试
5. 前端 `api/*.ts` 增加调用方法

### 7.3 新增因子

1. **先在 `factor-catalog/factors/<category>/<id>.yaml` 写元数据**（status=draft）
2. `python3.10 factor-catalog/scripts/validate_factors.py` 校验
3. 在 Java / Python 实现 `FactorComputer` / `BaseFactor`
4. 单测：相同输入 + 相同 `as_of` 应幂等
5. 影子运行至少 5 个交易日（status=shadow）
6. 评估通过后改 status=gray → online

### 7.4 新增策略

1. 实现 `Strategy` 接口
2. 注册到 `StrategyChain`
3. 回测验证（含与基准对比）
4. 灰度上线（仅部分行业 / 部分账户）
5. 评估通过后全量

### 7.5 新增 LLM Prompt

1. 在 `qt_llm_gateway.PromptRegistry` 注册（`id + version`）
2. 提供期望输出 JSON Schema
3. 单测：mock Provider 输出验证 schema
4. 回归测试：用历史输入对比新旧 Prompt 输出差异

## 8. PR review 关注点

- [ ] 是否触及合规红线？
- [ ] 是否影响契约？
- [ ] 是否影响 PIT 一致性？
- [ ] 是否有未覆盖的异常分支？
- [ ] 是否有 N+1 查询 / 全表扫描？
- [ ] 是否有 `Optional.get()` / `stream` 滥用？
- [ ] 是否在 Controller 写了业务？
- [ ] 是否在 Service 拼了 SQL？
- [ ] 是否在 domain 引了 infrastructure？
- [ ] 单测是否充分？
- [ ] 日志是否带 traceId？
- [ ] 错误码是否在 contracts 中？
