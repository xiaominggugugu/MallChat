# mallchat-ai 模块边界

这份文档只回答一个问题：

> `mallchat-ai` 这个新模块到底放什么，不放什么？

目标是避免 AI 功能一开始就污染旧 IM 主服务。

## 一句话结论

`mallchat-ai` 负责 AI 能力本身。

`mallchat-chat-server` 负责旧业务数据、权限校验、HTTP 入口和结果落库。

## 推荐模块关系

第一阶段先做 Maven 模块，不拆独立服务。

```text
mallchat-chat-server
-> 依赖 mallchat-ai
-> 调用 AI 服务接口
-> 负责权限、消息查询、结果保存

mallchat-ai
-> 不直接依赖 mallchat-chat-server
-> 不直接查旧业务表
-> 接收已经过滤好的消息上下文
-> 返回结构化 AI 结果
```

## mallchat-ai 放什么

可以放：

- AI 会话洞察接口
- AI 会话洞察 DTO
- Prompt 构建
- 模型路由接口
- LLM 调用抽象
- mock AI 实现
- 结构化输出校验
- 脱敏接口或脱敏结果对象
- AI 工作流编排接口

第一版建议包结构：

```text
mallchat-ai/
  src/main/java/com/abin/mallchat/ai/
    insight/
      AiInsightService
      AiInsightRequest
      AiInsightResult
      TaskCandidate
    workflow/
      AiInsightWorkflow
    prompt/
      InsightPromptBuilder
    model/
      ModelRouter
      ModelRouteDecision
      LlmClient
    privacy/
      PrivacyRedactor
      RedactedMessage
```

## mallchat-ai 不放什么

不要放：

- Controller
- `MessageDao`
- `RoomDao`
- `GroupMemberDao`
- `RoomAccessService` 的具体实现
- WebSocket 推送代码
- RocketMQ 消费者
- 旧 IM 业务逻辑
- 数据库 mapper
- 直接读 `message` 表的代码

原因：

- AI 模块不应该知道旧系统表结构。
- AI 模块不应该自己判断用户有没有权限。
- AI 模块以后可能拆成独立服务，所以要保持输入输出清晰。

## 数据怎么进 mallchat-ai

不要让 `mallchat-ai` 自己查消息。

正确流程：

```text
mallchat-chat-server
-> 获取当前 uid
-> RoomAccessService 校验 room 权限
-> MessageContextLoader 查询可见消息
-> 组装 AiInsightRequest
-> 调用 mallchat-ai
-> 保存 AI 结果和日志
```

`mallchat-ai` 只看到类似这样的输入：

```java
public record AiInsightRequest(
    Long operatorUid,
    Long roomId,
    List<AiMessageContext> messages
) {}
```

`AiMessageContext` 是已经过滤好的消息上下文：

```java
public record AiMessageContext(
    Long msgId,
    Long fromUid,
    String senderName,
    String content,
    String createTime
) {}
```

注意：

- 这里可以用 JDK 21 的 `record`。
- 如果旧项目还没整体升级，可以先在文档里定方向，代码阶段再决定是否先用普通 class。

## 权限怎么处理

权限不放在 `mallchat-ai`。

权限放在：

```text
mallchat-chat-server
```

核心服务：

```text
RoomAccessService
```

规则见：

```text
docs/modernization/04-room-access-design.md
```

AI 调用前必须完成：

```text
RoomAccessService.getVisibleRange(uid, roomId)
MessageContextLoader.loadRecentMessages(...)
```

然后才允许调用 `mallchat-ai`。

## 脱敏放哪里

第一阶段有两个选择。

### 方案 A：脱敏放 chat-server

流程：

```text
chat-server 查询消息
-> chat-server 脱敏
-> mallchat-ai 只收到脱敏后的消息
```

优点：

- 隐私边界最清楚。
- AI 模块拿不到原文敏感信息。

缺点：

- 脱敏能力和 AI 模块分散。

### 方案 B：脱敏接口放 mallchat-ai，实现由 chat-server 调用前执行

流程：

```text
mallchat-ai 定义 PrivacyRedactor
chat-server 调用 PrivacyRedactor
chat-server 再调用 AiInsightService
```

优点：

- 脱敏规则和 AI 能力放得近。

缺点：

- 边界稍微绕一点。

当前建议：

```text
第一版用方案 A。
先在 chat-server 完成最小规则脱敏。
后续再把通用脱敏能力抽到 mallchat-ai 或独立模块。
```

## 模型选择谁做

模型选择由 Java 程序做，不由模型自己决定。

第一版可以放在 `mallchat-ai`：

```text
ModelRouter
```

输入：

- AI 场景
- 消息数量
- 是否需要结构化输出
- 是否允许本地模型
- 是否需要高质量模型

输出：

```text
ModelRouteDecision
```

第一版可以先 mock：

```text
ROOM_INSIGHT -> MOCK_MODEL
```

后续再支持：

```text
LOCAL_7B
CLOUD_CHEAP
CLOUD_ADVANCED
EMBEDDING_MODEL
```

## 第一版调用链

```text
AiInsightController
-> 当前用户 uid
-> RoomAccessService
-> MessageContextLoader
-> PrivacyRedactor
-> AiInsightService
-> AiInsightWorkflow
-> ModelRouter
-> MockLlmClient
-> OutputValidator
-> AiInsightRepository
-> 返回前端
```

其中：

- `AiInsightController` 放在 `mallchat-chat-server`。
- `RoomAccessService` 放在 `mallchat-chat-server`。
- `MessageContextLoader` 放在 `mallchat-chat-server`。
- `AiInsightService` 接口可以放在 `mallchat-ai`。
- mock AI 实现放在 `mallchat-ai`。
- 结果持久化第一版放在 `mallchat-chat-server`。

## 第一版先做 mock

先不要急着接 Spring AI。

第一版 mock 结果示例：

```json
{
  "summary": "这是一个 mock 会话摘要。",
  "topics": ["消息链路", "AI 会话洞察"],
  "decisions": ["AI 不插入发消息主链路"],
  "taskCandidates": [],
  "risks": ["当前结果由 mock 生成"],
  "openQuestions": []
}
```

这样可以先验证：

- 模块结构能编译。
- Controller 能调通。
- 权限校验能跑。
- 消息上下文能传进 AI 模块。
- 前端以后有稳定响应格式。

## 后续再接 Spring AI

mock 跑通后，再替换：

```text
MockLlmClient
```

为：

```text
SpringAiLlmClient
```

这一步再考虑：

- OpenAI-compatible API
- 本地 Ollama / LM Studio
- 结构化输出
- token 用量
- 超时重试
- 调用日志

## 第一刀代码建议

第一刀只新增骨架，不接真实模型：

```text
mallchat-ai/pom.xml
mallchat-ai/src/main/java/.../AiInsightService.java
mallchat-ai/src/main/java/.../AiInsightRequest.java
mallchat-ai/src/main/java/.../AiInsightResult.java
mallchat-ai/src/main/java/.../MockAiInsightService.java
```

同时在根 `pom.xml` 增加：

```text
<module>mallchat-ai</module>
```

然后让 `mallchat-chat-server` 依赖：

```text
mallchat-ai
```

验证方式：

```text
mvn -B -DskipTests compile
```

## 当前结论

先别拆微服务。

先做：

```text
模块化
清晰输入输出
主服务控权限
AI 模块做智能
mock 先跑通
```
