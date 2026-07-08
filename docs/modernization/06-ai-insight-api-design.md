# AI 会话洞察 API 设计

这份文档只解决一个问题：

> 前端或用户怎么触发 AI 会话洞察？

第一版先设计 API，不接真实模型。

## API 目标

用户在某个 room 里主动点击：

```text
生成会话洞察
```

后端读取该 room 最近 N 条用户可见消息，返回结构化结果：

- 摘要
- 主题
- 关键决策
- 待办候选
- 风险点
- 未解决问题

## API 路径

第一版建议：

```text
POST /capi/ai/insight/room
```

原因：

- `/capi` 继续沿用当前前端接口风格。
- `/ai` 表示新 AI 能力。
- `/insight/room` 表示针对 room 生成洞察。

## 请求参数

请求体：

```json
{
  "roomId": 1,
  "messageLimit": 50
}
```

字段说明：

```text
roomId        必填，要分析的会话 id
messageLimit 选填，默认 50，最大 100
```

第一版不支持：

- 任意时间范围
- 全量历史消息
- 指定消息 id 列表

这些后续再做。

## 当前用户来源

当前用户不从请求体传。

当前用户来自：

```text
RequestHolder.get().getUid()
```

原因：

- 防止前端伪造 `uid`。
- 和旧接口风格保持一致。

## 权限校验

API 入口必须先做：

```text
RoomAccessService.getVisibleRange(uid, roomId)
```

如果无权限：

```text
直接抛业务异常
不查询消息
不调用 AI
不记录 AI 结果
```

权限规则见：

```text
docs/modernization/04-room-access-design.md
```

## 消息读取规则

第一版只读取最近 N 条可见文本消息。

规则：

```text
messageLimit 默认 50
messageLimit 最大 100
只读取当前用户可见范围内的消息
优先支持文本消息
过滤删除 / 撤回后不该展示的消息
```

读取动作放在：

```text
mallchat-chat-server
```

不放在：

```text
mallchat-ai
```

`mallchat-ai` 只接收已经过滤好的消息上下文。

## 调用链

第一版调用链：

```text
AiInsightController
-> RequestHolder 获取 uid
-> RoomAccessService 校验 room 权限
-> MessageContextLoader 读取最近可见消息
-> PrivacyRedactor 脱敏
-> AiInsightService.generateInsight
-> 返回结构化结果
```

第一版可以先不落库。

第二版再加：

```text
AiCallLog
AiInsightRepository
AiTaskCandidateRepository
```

## 返回结构

响应：

```json
{
  "summary": "本轮主要讨论了登录鉴权和 WebSocket token 续期。",
  "topics": ["登录鉴权", "WebSocket 鉴权"],
  "decisions": ["短期继续使用 JWT + Redis token 管理"],
  "taskCandidates": [
    {
      "assigneeUid": null,
      "assigneeName": "小明",
      "task": "整理登录鉴权流程文档",
      "deadline": "未明确",
      "confidence": 0.82,
      "sourceMsgIds": [101, 102]
    }
  ],
  "risks": ["token 续期策略需要补测试"],
  "openQuestions": ["是否需要双 token 方案"],
  "source": {
    "roomId": 1,
    "messageCount": 50,
    "startMsgId": 80,
    "endMsgId": 130
  }
}
```

字段说明：

- `summary`：短摘要。
- `topics`：讨论主题。
- `decisions`：已形成的结论。
- `taskCandidates`：待办候选，不是正式待办。
- `risks`：风险点。
- `openQuestions`：未解决问题。
- `source`：本次 AI 结果基于哪些消息生成。

## mock 返回格式

第一版没有真实模型时，返回固定 mock：

```json
{
  "summary": "这是一个 mock 会话摘要。",
  "topics": ["AI 会话洞察", "消息权限"],
  "decisions": ["AI 不直接读取旧业务表"],
  "taskCandidates": [],
  "risks": ["当前结果由 mock 生成"],
  "openQuestions": [],
  "source": {
    "roomId": 1,
    "messageCount": 0,
    "startMsgId": null,
    "endMsgId": null
  }
}
```

mock 阶段的目标不是智能效果。

mock 阶段只验证：

- API 能通。
- 当前用户能取到。
- room 权限校验能通。
- 消息上下文能组装。
- `mallchat-chat-server` 能调用 `mallchat-ai`。
- 返回结构稳定。

## 错误场景

第一版至少处理：

```text
roomId 为空
room 不存在
用户未登录
用户无权访问 room
messageLimit 超过最大值
可分析消息为空
AI 调用失败
```

AI 调用失败时：

```text
返回业务异常
后续记录 ai_call_log
不要影响原 IM 发消息功能
```

## 后续落库设计

第一版可以先不落库。

第二版建议新增：

```text
ai_call_log
ai_insight
ai_task_candidate
```

落库时机：

```text
AI 调用成功后
```

需要保存：

- 谁触发的
- 哪个 room
- 使用了多少条消息
- 来源消息范围
- 模型名称
- 成功 / 失败状态
- 生成结果

## Controller 放哪里

第一版：

```text
mallchat-chat-server
```

建议包：

```text
com.abin.mallchat.common.ai.controller
```

原因：

- 当前 HTTP API 都在主服务。
- 主服务能拿到 `RequestHolder`。
- 主服务能访问旧业务表和权限服务。

## Service 放哪里

主服务负责业务流程：

```text
AiInsightAppService
```

建议放：

```text
mallchat-chat-server
```

AI 模块负责智能生成：

```text
AiInsightService
```

建议放：

```text
mallchat-ai
```

## 第一刀代码顺序

建议顺序：

1. 新增 `mallchat-ai` 模块。
2. 在 `mallchat-ai` 定义请求和返回 DTO。
3. 在 `mallchat-ai` 定义 `AiInsightService`。
4. 在 `mallchat-ai` 写 `MockAiInsightService`。
5. 在 `mallchat-chat-server` 添加依赖。
6. 在 `mallchat-chat-server` 写 `AiInsightController`。
7. 先返回 mock。
8. 再接 `RoomAccessService` 和真实消息上下文。

## 当前结论

第一版 API 要小。

只做：

```text
用户主动触发
room 最近 N 条消息
权限先校验
返回结构化洞察
先 mock
不影响旧发消息链路
```
