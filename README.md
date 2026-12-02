# 知枢 · 企业知识问答 Agent

面向企业文档问答场景的 Java 后端项目，将知识切分、向量检索、会话记忆和工具调用接入统一聊天接口，提供普通回答、流式响应与轻量聊天页面。

**Java 17 · Spring Boot 3.5.9 · LangChain4j · Redis · PostgreSQL / pgvector**

构建与 9 项离线测试已通过；真实模型、Redis / pgvector 联调待完成。

[架构设计](docs/ARCHITECTURE.md) · [运行配置](docs/CONFIGURATION.md) · [API 文档](docs/API.md) · [测试说明](docs/VERIFICATION.md)

## 1. 项目简介

知枢围绕“文档如何进入知识库、回答如何获得上下文、连续对话如何保留记忆”组织后端链路。检索与会话能力由 LangChain4j 装配，向量存储使用 pgvector，对话记忆使用 Redis，模型通过 DashScope 接入。

## 2. 核心功能

- **知识检索问答**：加载本地 Markdown / 文本文档，切分并向量化，召回相关片段作为回答上下文。
- **连续对话**：按 `sessionId` 管理消息窗口，最多保留 20 条消息，使用 Redis 存储记忆。
- **流式回答**：提供 `Flux<String>` 接口，客户端可按 `text/event-stream` 接收片段。
- **工具调用**：保留时间、知识追加、邮件和搜索 MCP 适配；外部工具及知识写入默认关闭。
- **调用观测**：通过模型监听器记录调用次数、错误、耗时和 Token 用量，接入 Micrometer。

## 3. 技术栈

| 层次 | 技术 | 用途 |
| --- | --- | --- |
| 后端 | Java 17、Spring Boot 3.5.9、Spring MVC | HTTP 接口、配置与应用装配 |
| AI / RAG | LangChain4j 1.1.0，集成组件 1.1.0-beta7 | 模型、检索、记忆和工具装配 |
| 模型适配 | DashScope / Qwen | 聊天、流式生成与 Embedding |
| 状态与检索 | Redis、PostgreSQL + pgvector | 会话记忆、向量持久化 |
| 观测与测试 | Actuator、Micrometer、JUnit 5、Mockito、MockMvc | 指标、离线验证 |
| 构建与页面 | Maven、原生 HTML / JavaScript | 打包、轻量交互页面，无需 Node 构建 |

## 4. 系统架构与请求流程

```mermaid
flowchart LR
    UI[聊天页面 / HTTP 客户端] --> API[AiChatController]
    API --> AI[AiServices]
    AI <--> MEM[(Redis 会话记忆)]
    AI <--> RAG[ContentRetriever]
    RAG --> EMB[EmbeddingModel]
    RAG <--> PG[(pgvector)]
    AI --> MODEL[DashScope ChatModel]
    MODEL --> API
    API --> UI
    DOC[本地文档] --> ING[切分 / Embedding / 入库]
    ING --> PG
    AI -. 按配置装配 .-> TOOL[Tools / MCP]
```

文档导入与聊天请求是两条独立链路：导入负责构建向量数据，聊天负责召回上下文、加载会话记忆并调用模型。完整调用位置见[架构设计](docs/ARCHITECTURE.md)。

## 5. 核心技术实现

| 实现 | 当前设计 | 代码入口 |
| --- | --- | --- |
| 文档切分与召回 | 按段落切分，300 字符窗口、100 字符重叠；最多召回 5 条，最低分数 0.25 | [RagConfig](src/main/java/com/shanyangcode/infinitechatagent/config/RagConfig.java) |
| 来源元数据 | 保留 `file_name`，并将来源名加入片段文本 | [RagConfig](src/main/java/com/shanyangcode/infinitechatagent/config/RagConfig.java) |
| 对话记忆 | `MessageWindowChatMemory` + Redis，20 条窗口，默认 TTL 3600 秒 | [AiChatService](src/main/java/com/shanyangcode/infinitechatagent/ai/AiChatService.java) |
| 可选工具 | 条件装配与 `ObjectProvider` 注入，关闭外部工具不阻断核心 Bean 装配 | [AiChatService](src/main/java/com/shanyangcode/infinitechatagent/ai/AiChatService.java) |
| 向量持久化 | 默认 1024 维，启动不删除已有表；维度须与实际模型输出匹配 | [EmbeddingStoreConfig](src/main/java/com/shanyangcode/infinitechatagent/config/EmbeddingStoreConfig.java) |
| 模型调用指标 | Listener 记录请求、失败、耗时与 Token，注册到 `MeterRegistry` | [Monitor](src/main/java/com/shanyangcode/infinitechatagent/Monitor/) |

## 6. 项目目录结构

```text
src/main/java/com/shanyangcode/infinitechatagent/
├── ai/            # AI 服务接口与装配
├── config/        # 模型、RAG、Redis、向量库和 MCP 配置
├── controller/    # 聊天、流式回答、知识追加接口
├── job/           # 文档导入
├── tool/          # 工具适配
├── Monitor/       # 模型调用指标
└── common/、model/、Exception/
src/main/resources/
├── application*.yml
├── docs/demo.md
├── front/         # 聊天页面
└── system-prompt/
src/test/          # 9 项离线测试
docs/              # 架构、配置、接口与验证说明
```

## 7. 本地运行与环境配置

**构建与离线验证**不需要模型 Key 或中间件：

```powershell
mvn verify
```

**真实聊天与 RAG 联调**需要 Redis、启用 vector 扩展的 PostgreSQL，以及自己的 DashScope 模型权限与凭据。配置字段见 [.env.example](.env.example)；Spring Boot 不会自动加载 `.env`，请在终端或 IDE 中设置环境变量。

```powershell
New-Item -ItemType Directory -Force data/docs | Out-Null
Copy-Item src/main/resources/docs/*.md data/docs/
java -jar target/InfiniteChat-Agent-0.0.1-SNAPSHOT.jar
```

首次入库需要显式设置 `RAG_LOAD_ON_STARTUP=true`，会调用 Embedding API；当前没有重复导入去重，应按需启用。默认页面入口为 `http://127.0.0.1:10010/api/gpt.html`。完整前置条件和运行步骤见[运行配置](docs/CONFIGURATION.md)。

## 8. API 接口说明

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/chat` | 返回回答文本 |
| POST | `/api/streamChat` | 流式回答；客户端使用 `Accept: text/event-stream` |
| POST | `/api/insert` | 追加问答知识，默认禁用并返回 HTTP 403 |

聊天请求：

```json
{"sessionId": 1001, "userId": 1, "prompt": "项目采用什么技术栈？"}
```

字段、响应格式与错误处理见 [API 文档](docs/API.md)。

## 9. 测试与验证

| 测试范围 | 数量 |
| --- | --- |
| AI 核心及可选工具装配 | 2 |
| 普通/流式接口、写入禁用、页面静态访问 | 4 |
| 文档加载、来源元数据、检索管线及导入开关 | 3 |

共 9 项离线测试。模型回复使用 Mockito，检索使用合成向量与内存存储；这些结果不代表真实模型效果、Redis / pgvector 持久化或在线部署已验证。详见[测试说明](docs/VERIFICATION.md)。

## 10. 后续规划

- 完成真实模型、Redis 与 pgvector 的最小端到端联调。
- 建立检索质量基线，补充引用展示与评测用例。
- 完善文档重复导入处理、失败补偿和知识写入校验。
- 补充身份认证、知识访问控制、调用限额与监控标签治理。

来源与署名保留在 [SOURCE.md](SOURCE.md)；本项目基于第三方教学工程进行学习与工程化整理。
