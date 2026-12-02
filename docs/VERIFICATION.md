# 知枢 · 企业知识问答 Agent：测试与验证

## 自动化检查

项目当前包含 9 项离线测试，无需真实模型、Redis 或 PostgreSQL。2026-12-02 本地 Maven verify：**BUILD SUCCESS，9 tests，0 failures，0 errors，0 skipped**。使用 JDK 17 和 Maven 3.9.4。两份页面的内联 JavaScript 通过 node --check。

| 测试类 | 数量 | 验证行为 |
| --- | --- | --- |
| AiChatWiringTests | 2 | 核心 AI 装配，以及可选工具存在/缺省两种情况 |
| InfiniteChatAgentApplicationTests | 4 | 普通回答委托、流式响应、写入禁用、静态页面访问 |
| RagPipelineTests | 3 | Markdown 加载与切分、file_name 元数据、示例检索、导入显式启用 |

源码位于 [src/test](../src/test/)。聊天回复通过 Mockito 提供；RAG 管线使用实际切分/装配逻辑、确定性合成向量及内存存储。MockMvc 使用测试 Servlet 上下文，不启动真实 HTTP 服务。

```powershell
mvn verify
```

## 已覆盖与待验证

| 能力 | 当前证据 |
| --- | --- |
| Java 编译与 Spring Boot 打包 | Maven verify |
| API 层及流式响应处理 | 模拟模型 + MockMvc |
| 文档切分、来源元数据、检索管线 | 合成向量 + 内存存储 |
| 外部工具可选装配 | 测试替身；不执行真实邮件或 MCP |
| HTML 静态资源与脚本语法 | MockMvc、node --check；不代表完整浏览器联调 |
| 真实模型回答、Embedding 语义效果 | 待验证 |
| Redis 会话记忆、pgvector 持久化与重启恢复 | 待验证 |
| 实际服务完整启动、Docker 运行、在线 Demo | 待验证 |
| 性能、并发、召回率、答案准确率 | 未建立测量结果 |

## 已知限制

自动导入未做去重，加载失败当前仅记录日志；文件追加与向量更新可能部分成功。身份认证、知识权限、额度控制、写入路径约束仍需完善。模型指标标签基数与流式上下文跨线程传递也需专门验证。

这些边界对应后续工程工作，不以测试替身结果替代真实运行结论。
