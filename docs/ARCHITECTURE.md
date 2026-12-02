# 知枢 · 企业知识问答 Agent：架构与核心实现

## 组件边界

项目为单个 Spring Boot Maven 工程。Controller 负责 HTTP 输入和响应；AiServices 装配模型、检索、记忆和工具；Redis 保存会话记忆；pgvector 保存文档向量。当前没有独立前端构建工程或多 Agent 调度服务。

| 组件 | 实现位置 | 职责 |
| --- | --- | --- |
| HTTP 接口 | [AiChatController](../src/main/java/com/shanyangcode/infinitechatagent/controller/AiChatController.java) | `/chat`、`/streamChat`、`/insert` |
| AI 装配 | [AiChatService](../src/main/java/com/shanyangcode/infinitechatagent/ai/AiChatService.java) | 模型、检索器、会话记忆、可选工具 |
| RAG | [RagConfig](../src/main/java/com/shanyangcode/infinitechatagent/config/RagConfig.java) | 文档切分、元数据变换、入库器和检索器 |
| 文档导入 | [RagDataLoader](../src/main/java/com/shanyangcode/infinitechatagent/job/RagDataLoader.java) | 根据开关加载本地文档并入库 |
| 记忆 / 向量库 | [config](../src/main/java/com/shanyangcode/infinitechatagent/config/) | Redis、pgvector Bean 配置 |
| 指标 | [Monitor](../src/main/java/com/shanyangcode/infinitechatagent/Monitor/) | 请求、错误、耗时、Token 指标注册 |

## 文档导入链路

```mermaid
sequenceDiagram
    participant L as RagDataLoader
    participant F as 本地文档
    participant I as EmbeddingStoreIngestor
    participant E as EmbeddingModel
    participant P as pgvector
    L->>F: 加载 RAG_DOCS_PATH
    L->>I: ingest(documents)
    I->>I: 段落切分并保留 file_name
    I->>E: 批量 Embedding
    I->>P: 写入向量、文本和元数据
```

`DocumentByParagraphSplitter(300, 100)` 使用字符长度窗口与重叠，不是 300 Token。片段转换将来源文件名加入文本，并保留 `file_name` 元数据。默认向量维度 1024，必须与实际 Embedding 输出匹配。

导入默认关闭。当前加载失败只记录日志，不会据此终止整个应用；启动成功不能证明入库成功。当前没有内容哈希去重或增量同步，重复导入需要后续治理。

## 聊天链路

1. Controller 接收 `sessionId`、`userId`、`prompt`，设置调用监控上下文。
2. AiServices 根据 `sessionId` 使用消息窗口，记忆经 RedisChatMemoryStore 保存，最大 20 条。
3. ContentRetriever 对查询生成向量，检索 pgvector；最多 5 条，最低相似度分数 0.25。
4. 检索上下文、系统提示词、会话消息共同参与模型请求。
5. 普通接口返回 String；流式接口返回 Flux，客户端可用 SSE 接收文本片段。

以上为源码装配关系。`userId` 当前用于监控上下文，不构成身份认证；客户端传入的 `sessionId` 也不等于已实现租户隔离或知识访问权限。

## 工具与观测

TimeTool 在核心装配中提供时间查询。邮件、搜索 MCP 和知识写入通过条件配置与 ObjectProvider 按需注入；默认关闭外部工具和知识写入。可选 Bean 存在与缺省的装配已在离线测试覆盖，外部工具执行未验证。

模型 Listener 调用 Micrometer 记录请求数、错误数、响应时间和 Token。Actuator 默认只开放 health、info；虽然有 Prometheus registry 依赖，默认并未暴露 prometheus HTTP 端点。当前 user/session/error 标签的基数、流式上下文跨线程传递仍需评估，不能描述为完整生产观测平台。

## 实现边界

- 检索由 EmbeddingStoreContentRetriever 完成；当前未接入额外排序阶段，索引与检索质量尚未建立实测基线。
- 输入 Guardrail 仅做少量关键词匹配，不是完整内容安全体系。
- 文件追加与向量写入是顺序操作，没有跨存储事务；后一步失败可能出现部分成功。
- 当前未实现鉴权、租户/文档权限、调用限额及检索质量评测基线。
- 不声明生产就绪、压测吞吐、回答准确率或在线 Demo。
