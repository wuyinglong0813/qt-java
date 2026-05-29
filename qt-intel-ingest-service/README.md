# qt-intel-ingest-service

**状态**：P0 占位（pom 已就位，业务代码留待 MVP 阶段）。

## 职责
- 公告 / 新闻 / 研报 / 龙虎榜 / 北向资金 / 融资融券 / 产业链事件 / 社媒舆情采集
- 多源去重（基于 `IntelEventV1.dedupHash`）
- 归一化为 `IntelEventV1` 消息后写入 Kafka topic `intel.events.v1`

## 关键约束
- 必须使用「事件可观测时间」（`observableEpochMs`）做 PIT 一致性，禁止使用「事件发生时间」
- 爬虫遵守 robots 与频控；数据源许可范围必须显式声明
