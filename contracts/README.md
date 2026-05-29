# QuantumTrade Contracts

跨语言契约的**单一可信源**（Single Source of Truth）。Java、Python、前端三端共享，禁止任一端私自维护副本。

## 目录约定

| 目录 | 用途 | 工具链 |
|---|---|---|
| `proto/` | gRPC 同步调用契约（Java ↔ Python） | `buf` / `protoc` |
| `avro/` | Kafka 异步消息 schema | Confluent Schema Registry |
| `openapi/` | 对外 REST 接口契约 | `oasdiff` 兼容性校验 |
| `errors/` | 全局错误码字典 | 两端代码生成器读取 |
| `scripts/` | CI 校验脚本 | Python 3.11+ |

## 兼容性规约（红线，违反即拒）

1. **只追加字段，不删除、不重命名**。删除字段需先标记 `deprecated`，下线至少跨 1 个 major 版本。
2. **枚举只 append，不重排序、不重定义语义**。废弃值保留，不允许复用旧序号。
3. **字段语义不重定义**。同名字段含义变更必须升 `major` 版本（如 `MarketBarV1` → `MarketBarV2`）并双跑过渡。
4. **必填字段不可改为可选，可选字段不可改为必填**（破坏序列化兼容性）。
5. **消息体顶层必须带 `schemaVersion`（int32，从 1 开始）和 `traceId`（string）字段**，前者用于演进识别，后者用于全链路追踪。
6. **任何变更走 PR review**，CI 必须跑 `scripts/validate_contracts.py` 全绿才可合并。

## 版本号语义

`MarketBarV1` / `MarketBarV2` 的 `V{N}` 是 **major 版本号**，breaking change 时递增。
非 breaking 的 minor 演进（追加字段、追加枚举值）直接在原文件原地修改，不递增文件名。

## 跨端使用约定

| 端 | 引用方式 |
|---|---|
| Java | `infra-common` 模块的代码生成插件（Maven `protobuf-maven-plugin` / `avro-maven-plugin`）读取此目录 |
| Python | 环境变量 `QT_CONTRACTS_DIR` 指向本目录，`packages/common` 提供加载工具 |
| 前端 | `openapi/` 通过 `openapi-typescript` 生成 TS 类型（在前端仓内执行，输入路径由环境变量 `QT_CONTRACTS_DIR` 指定） |

开发期默认相对路径：`../../IdeaProjects/wutest/QuantumTrade/contracts`（Python / 前端仓视角）。

## 兼容性自检

```bash
cd contracts
python scripts/validate_contracts.py
```

输出示例：

```
[OK] proto: 1 file(s) parsed
[OK] avro:  3 file(s) parsed, schemaVersion/traceId present
[OK] openapi: 1 file(s) parsed
[OK] errors: 12 code(s), unique
```

## 免责声明

本仓库定义的任何信号、概率、风险提示字段均为**辅助研究输出**，不构成投资建议。
