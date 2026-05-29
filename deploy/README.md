# deploy — 本地开发环境一键启动

## 适用范围

- **开发期**：在一台开发机上跑通 P0 / MVP 全链路，验证联调
- **不适用**：生产环境（生产请用单独的 helm / terraform 仓，本目录不提供）

## 资源占用

| Profile | 服务 | 内存（粗估） | CPU |
|---|---|---|---|
| 默认（最小可联调） | kafka / redis / mysql / prometheus / grafana / loki / promtail | ~2.2 GB | < 1 core |
| `--profile clickhouse` | + clickhouse | +1.5 GB | +0.3 core |
| `--profile minio` | + minio | +0.3 GB | 极小 |
| `--profile nacos` | + nacos | +0.5 GB | 极小 |
| `--profile vector` | + milvus（向量库） | +1.5 GB | +0.3 core |

> 默认 profile 设计目标：8GB 内存的 Mac/Linux 即可跑通 P0 全链路。

## 快速开始

```bash
cd ~/IdeaProjects/wutest/QuantumTrade/deploy

# 1. 拷贝 env 模板
cp env/.env.example env/.env

# 2. 起最小集（首启拉镜像 ~5 分钟）
docker compose --env-file env/.env -f docker-compose.dev.yml up -d

# 3. 查看
docker compose -f docker-compose.dev.yml ps
docker compose -f docker-compose.dev.yml logs -f --tail=100

# 4. 启 ClickHouse / MinIO / Nacos（按需）
docker compose -f docker-compose.dev.yml --profile clickhouse --profile minio --profile nacos up -d

# 5. 停
docker compose -f docker-compose.dev.yml down
# 完整清理（含数据卷）
docker compose -f docker-compose.dev.yml down -v
```

## 服务端口约定

| 服务 | 容器内 | 宿主机 | 说明 |
|---|---|---|---|
| Kafka | 9092 | **9092** | KRaft 单节点（无 ZK） |
| Redis | 6379 | **6379** | 无密码（仅本地） |
| MySQL | 3306 | **3307** | 避开本机已用 3306；账号 `qt/qt_pass` |
| ClickHouse HTTP | 8123 | **8123** | profile=clickhouse |
| ClickHouse TCP | 9000 | **9001** | 避开 minio 9000 |
| MinIO API | 9000 | **9000** | profile=minio；账号 `qt/qt_pass1234` |
| MinIO Console | 9001 | **9091** | 避开 ClickHouse |
| Nacos | 8848 | **8848** | profile=nacos |
| Prometheus | 9090 | **9090** | |
| Grafana | 3000 | **3001** | 避开前端约定段；admin/admin |
| Loki | 3100 | **3100** | |

> 端口若已被占用，改 `env/.env` 中对应 `*_HOST_PORT` 变量。

## Java / Python / 前端启动

本 compose 只起基础设施。应用层走本地 IDE：

| 应用 | 命令 | 端口 |
|---|---|---|
| qt-platform-gateway | `mvn -pl qt-platform-gateway spring-boot:run` | 3080 |
| qt-market-data-service | `mvn -pl qt-market-data-service spring-boot:run` | 3081 |
| qt-factor-service | `mvn -pl qt-factor-service spring-boot:run` | 3082 |
| qt-risk-service | `mvn -pl qt-risk-service spring-boot:run` | 3083 |
| qt-strategy-service | `mvn -pl qt-strategy-service spring-boot:run` | 3084 |
| ai-inference (Python) | `cd ~/PycharmProjects/QuantumTrade && uv run qt-ai-inference` | 4080 |
| web 控制台 | `cd ~/WebstormProjects/QuantumTrade && npm run dev` | 5173 |

## 排错速查

| 症状 | 可能原因 | 处置 |
|---|---|---|
| Kafka 无法启动 | 端口被占 / KAFKA_CFG_NODE_ID 冲突 | `lsof -i :9092` 释放，或修改 .env |
| Grafana 看不到 Prometheus 数据 | datasource 路径错 | 浏览器登录 `localhost:3001` → Connections 检查 |
| 容器频繁 OOMKilled | 内存不足 | 减少 profile，仅启 redis/mysql 验证 |
| Loki 查询慢 / 空 | promtail 未挂日志卷 | 检查 promtail-config.yml 中的 path |

## 安全提醒

- 默认密码仅适用**本机开发**；上线必须经 KMS / Vault 注入
- compose 暴露端口仅监听 `127.0.0.1`（已显式配置）
- 不要把 `env/.env` 提交到 Git（已加入 .gitignore）
