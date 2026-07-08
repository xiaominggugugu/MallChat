# 项目进度

这个文件是给未来新窗口看的。新窗口先读这里，不用重新梳理。

## 当前分支

```text
feature/ai-enhanced-im
```

不要在 `main` 上做现代化改造。

## 当前方向

MallChat 正在从：

```text
IM + 电商噱头项目
```

改成：

```text
AI 增强的 IM 与团队协作系统
```

电商不是新方向的一部分。

## 当前决策

- `main` 保持旧项目基线。
- `feature/ai-enhanced-im` 是改造分支。
- 先写文档和新增模块。
- 不要一开始大改旧代码。
- 先做 `mallchat-ai` Maven 模块，不急着拆独立 AI 服务。
- 第一个 AI 功能做 AI 会话洞察。
- AI 从第一天就要注意消息权限和隐私。
- AI 编排由 Java 后端控制；模型只负责生成内容。
- 选模型、脱敏、权限校验、审计、落库都由 Java 程序负责。

## 当前技术基线

旧项目：

- Java 目标版本：1.8
- Spring Boot：2.6.7
- 构建：Maven 多模块
- 主服务：`mallchat-chat-server`
- 公共模块：`mallchat-tools`
- 数据库脚本：`docs/mallchat.sql`

本地验证：

```text
JDK: Amazon Corretto 8
Maven: IntelliJ 自带 Maven 3.9.9
命令: mvn -B -DskipTests compile
结果: BUILD SUCCESS
```

备注：

- 全局命令行没有 `mvn`。
- IntelliJ Maven 路径：
  `/Applications/IntelliJ IDEA 2.app/Contents/plugins/maven/lib/maven3/bin/mvn`
- Corretto 8 路径：
  `/Users/xiaomingguaiguai/Library/Java/JavaVirtualMachines/corretto-1.8.0_372/Contents/Home`
- 本机默认 Java 是 JDK 21。
- 本机没有 Docker。
- 当前阶段不需要 Docker。

## 已创建文档

- `docs/modernization/00-project-direction.md`
- `docs/modernization/01-implementation-roadmap.md`
- `docs/modernization/PROJECT_PROGRESS.md`
- `docs/modernization/02-current-im-message-flow.md`
- `docs/modernization/03-login-websocket-flow.md`
- `docs/modernization/04-room-access-design.md`
- `docs/modernization/05-ai-module-boundary.md`
- `docs/modernization/06-ai-insight-api-design.md`

## 已完成代码

- 根 `pom.xml` 已增加 `mallchat-ai` module。
- 已新增 `mallchat-ai/pom.xml`。
- 已新增 AI 会话洞察 DTO。
- 已新增 `AiInsightService`。
- 已新增 `MockAiInsightService`。
- 已用 Corretto 8 全量编译通过。
- `mallchat-chat-server` 已依赖 `mallchat-ai`。
- 已新增 `AiInsightController`。
- 已新增 `POST /capi/ai/insight/room` mock API。
- mock API 已用 Corretto 8 全量编译通过。
- 已新增 `RoomAccessService`。
- 已新增 `RoomVisibleRange`。
- `AiInsightController` 已在调用 AI 前接入 room 权限校验。
- room 权限校验已用 Corretto 8 全量编译通过。
- 已新增 `MessageContextLoader`。
- AI mock API 已能根据 `RoomVisibleRange` 加载最近可见文本消息。
- mock 返回的 `source.messageCount/startMsgId/endMsgId` 已基于真实消息上下文计算。
- 真实消息上下文链路已用 Corretto 8 全量编译通过。

## 立刻下一步

增加第一版正式脱敏处理，避免把手机号、邮箱、token 等敏感内容直接交给 AI。

建议文件：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/ai/service/PrivacyRedactor.java
mallchat-chat-server/src/main/java/com/abin/mallchat/common/ai/service/impl/PrivacyRedactorImpl.java
mallchat-chat-server/src/main/java/com/abin/mallchat/common/ai/service/impl/MessageContextLoaderImpl.java
```

需要覆盖：

- 脱敏手机号。
- 脱敏邮箱。
- 脱敏疑似 token / key。
- `MessageContextLoaderImpl` 调用脱敏服务后再组装 `AiInsightMessage.content`。
- 第一版规则简单可读，不要引入复杂依赖。
- 保证全项目能编译。

## 下一步之后

1. 再考虑 AI 结果落库。
2. 再接真实模型抽象和模型路由。

## 当前已明确的可执行设计

AI 读取消息前必须经过 `RoomAccessService`。

第一版能力：

- 判断用户是否能访问 room。
- 判断单聊用户是否是双方之一。
- 判断普通群聊用户是否是群成员。
- 判断热门群是否允许登录用户读取。
- 给消息查询提供最大可见消息 id。

当前倾向：

- `RoomAccessService` 放在 `mallchat-chat-server`。
- `mallchat-ai` 不直接查旧业务表。
- `mallchat-ai` 只接收已经过滤后的消息上下文。

`mallchat-ai` 模块边界：

- 放 AI DTO、Prompt、模型路由、LLM 抽象、mock AI 实现。
- 不放 Controller、DAO、旧 IM 业务逻辑、WebSocket、RocketMQ。
- `mallchat-chat-server` 负责当前用户、权限、消息查询、结果保存。
- 第一版先 mock，不接真实 Spring AI。

AI 会话洞察 API：

- 路径：`POST /capi/ai/insight/room`
- 当前用户来自 `RequestHolder.get().getUid()`，不从请求体传。
- 请求体只需要 `roomId` 和可选 `messageLimit`。
- `messageLimit` 默认 50，最大 100。
- 第一版先 mock，不影响旧发消息链路。

## 重要提醒

用户喜欢短文档。太多上下文会烦。

以后恢复项目时，先读这个文件，再读：

1. `docs/modernization/00-project-direction.md`
2. `docs/modernization/01-implementation-roadmap.md`

然后继续做“立刻下一步”。
