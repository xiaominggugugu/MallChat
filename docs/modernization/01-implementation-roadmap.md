# MallChat AI 改造路线图

## 当前项目目标

把 MallChat 做成 **AI 增强的 IM 与团队协作系统**。

AI 功能必须嵌入真实 IM 业务：

- 消息
- 群聊
- @ 提醒
- 待办
- 决策
- 提醒
- 个人工作上下文
- 团队知识

不做电商功能。

## Phase 0：基线与理解

状态：进行中

目标：

- `main` 保持旧项目基线。
- `feature/ai-enhanced-im` 用来做改造。
- 确认旧项目能编译。
- 梳理现有 IM 消息链路。
- 梳理登录和 WebSocket 链路。
- 梳理和 IM / AI 有关的数据库表。

已完成：

- 创建分支 `feature/ai-enhanced-im`。
- 用 JDK 8 + IntelliJ Maven 3.9.9 验证旧项目编译成功。
- 创建项目方向文档。
- 创建路线图和进度文档。

下一步：

- 写当前 IM 消息链路文档。
- 写登录 / WebSocket 链路文档。
- 找出 AI 读取消息前需要做哪些权限校验。

## Phase 1：AI 会话洞察 MVP

这是第一个真正的 AI 功能。

目标：

> 读取某个群聊最近的消息，生成结构化会话洞察。

输入：

- `roomId`
- 消息条数或时间范围
- 当前用户 id

输出示例：

```json
{
  "summary": "本轮主要讨论了登录鉴权和 WebSocket token 续期。",
  "topics": ["登录鉴权", "WebSocket 鉴权"],
  "decisions": ["短期继续使用 JWT + Redis token 管理"],
  "taskCandidates": [
    {
      "assignee": "小明",
      "task": "整理登录鉴权流程文档",
      "deadline": "未明确",
      "confidence": 0.82
    }
  ],
  "risks": ["token 续期策略需要补测试"],
  "openQuestions": ["是否需要双 token 方案"]
}
```

必须遵守的业务规则：

- 只有群成员能生成该群的会话洞察。
- AI 只能读取当前用户有权限看的消息。
- 只读取最近 N 条消息，或限定时间范围。
- 待办先生成候选，不自动创建正式待办。
- AI 调用需要能审计。

可能涉及的模块：

- 新模块：`mallchat-ai`
- 接入模块：`mallchat-chat-server`
- 现有消息数据：`Message`、`Room`、`RoomGroup`、`GroupMember`、`Contact`
- 文档目录：`docs/modernization/`

后续可能新增的表：

```text
ai_call_log
ai_insight
ai_task_candidate
```

## AI 编排边界

AI 编排由 Java 后端控制，不能把流程决策交给模型。

原则：

```text
Java 后端 = 流程负责人 / 权限管理员 / 审计者
LLM 模型 = 能力组件 / 文本生成器
```

Java 程序负责：

- 权限校验
- 消息可见性判断
- 上下文加载
- 脱敏
- 模型选择
- Prompt 组装
- 调用日志
- 结构化输出校验
- 结果落库
- 失败兜底

模型负责：

- 摘要生成
- 待办候选提取
- 风险点提取
- 问答文本生成

第一版推荐工作流：

```text
AiInsightWorkflow
-> RoomAccessChecker
-> MessageContextLoader
-> PrivacyRedactor
-> ModelRouter
-> PromptBuilder
-> LlmClient
-> OutputValidator
-> AiAuditLogger
-> InsightRepository
```

重要规则：

- 模型选择由 `ModelRouter` 决定。
- 脱敏由 `PrivacyRedactor` 在调用模型前完成。
- 权限校验必须发生在读取消息前。
- 不能把用户无权访问的消息交给模型。
- 不能让模型自己决定用户能不能看数据。
- 后续即使做 Tool Calling，工具入参和权限也必须由 Java 校验。

推荐实现顺序：

1. 新增 `mallchat-ai` Maven 模块骨架。
2. 定义 AI 会话洞察 DTO 和服务接口。
3. 先做 mock AI 洞察实现。
4. 设计从聊天服务查询消息的边界。
5. 在读取消息前加权限校验。
6. 增加生成会话洞察的 API。
7. 增加 AI 洞察结果和调用日志持久化。
8. 最后再接 Spring AI 和真实模型。

## Phase 2：个人工作台

目标：

> 帮每个用户从聊天记录里整理自己的工作上下文。

功能：

- 我的待办候选
- 我答应过的事情
- 需要关注的 @ 我的消息
- 今日工作摘要
- 智能提醒
- 个人知识库

重要规则：

- 个人工作台只能读取当前用户自己有权限访问的数据。

## Phase 3：语义搜索与知识库

目标：

> 用户可以用自然语言查询自己有权限访问的历史消息和知识。

功能：

- 历史消息语义搜索
- 返回原始消息引用
- 权限过滤后的 RAG
- 团队知识库
- 决策记录

这个阶段放在 AI 会话洞察稳定之后。

## 暂时不做

早期先不要做：

- 独立 AI 微服务
- Multi-Agent 框架
- 会主动打断群聊的 AI 助手
- 电商功能
- 把 Docker 作为前置条件
- 大规模重写旧 IM 代码
- 在基线文档不清楚前，一次性升级 Spring Boot 3

## 第一版演示成功标准

第一版做到这些就算成功：

- 旧 IM 项目仍然能编译。
- AI 代码尽量和旧代码隔离。
- 用户可以对自己所在群生成会话洞察。
- 系统读取的是真实消息表数据。
- 输出是结构化结果。
- 入口处有隐私和权限规则。
- 实现可以从 mock AI 平滑替换成 Spring AI。
