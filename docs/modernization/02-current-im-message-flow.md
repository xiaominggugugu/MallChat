# 当前 IM 消息链路

这份文档记录旧 MallChat 的发消息主链路。

目的：

- 后续做 AI 会话洞察时，知道消息从哪里来。
- 避免一开始乱改旧 IM 主流程。
- 找到 AI 可以安全读取消息的位置。

## 总览

当前发送消息链路大致是：

```text
HTTP 发消息接口
-> ChatService.sendMsg
-> 消息类型策略校验并保存 message
-> 发布 MessageSendEvent
-> 事务监听器发送 RocketMQ 消息
-> MsgSendConsumer 消费
-> 更新房间和会话列表
-> 发送 Push 消息
-> PushConsumer 消费
-> WebSocket 推送给在线用户
```

## 1. 发消息 API 入口

文件：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/chat/controller/ChatController.java
```

接口：

```text
POST /capi/chat/msg
```

方法：

```text
sendMsg(@RequestBody ChatMessageReq request)
```

做的事：

- 从 `RequestHolder` 获取当前登录用户 `uid`。
- 调用 `chatService.sendMsg(request, uid)`。
- 再调用 `chatService.getMsgResp(msgId, uid)` 返回前端展示用消息。

注意：

- 这里有频控注解。
- 这里不是 AI 读取消息的最佳位置。

## 2. 发送前权限校验

文件：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/chat/service/impl/ChatServiceImpl.java
```

方法：

```text
sendMsg(ChatMessageReq request, Long uid)
```

内部先调用：

```text
check(request, uid)
```

校验逻辑：

- 热门全员群：跳过成员校验。
- 单聊：校验房间关系是否正常，发送者是否属于该单聊。
- 普通群聊：校验发送者是否还是群成员。

这块对 AI 很重要：

- AI 读取群聊消息前，也应该做类似的“当前用户是否有权限访问 room”的校验。

## 3. 消息类型策略

发送消息不会直接在 `ChatServiceImpl` 里写死所有类型。

它会根据消息类型选择策略：

```text
MsgHandlerFactory.getStrategyNoNull(request.getMsgType())
```

核心文件：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/chat/service/strategy/msg/AbstractMsgHandler.java
mallchat-chat-server/src/main/java/com/abin/mallchat/common/chat/service/strategy/msg/MsgHandlerFactory.java
```

主流程：

```text
checkAndSaveMsg
-> 参数转换
-> Bean 校验
-> 子类扩展校验
-> MessageAdapter.buildMsgSave
-> messageDao.save
-> 子类扩展保存
```

## 4. 文本消息保存

文本消息处理器：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/chat/service/strategy/msg/TextMsgHandler.java
```

它会做：

- 回复消息校验。
- @ 用户校验。
- @ 全体成员权限校验。
- 敏感词过滤。
- URL 内容识别。
- 保存 `content`。
- 保存 `extra.atUidList`。
- 保存回复消息信息。

AI 会话洞察第一版可以先重点支持文本消息。

后续再考虑：

- 图片
- 文件
- 语音
- 视频
- 表情

## 5. 消息表

核心实体：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/chat/domain/entity/Message.java
```

核心表：

```text
message
```

关键字段：

```text
id
room_id
from_uid
content
reply_msg_id
status
gap_count
type
extra
create_time
update_time
```

AI 会话洞察最少需要：

- `room_id`
- `from_uid`
- `content`
- `type`
- `extra.atUidList`
- `create_time`

## 6. 消息发送事件

消息保存后，`ChatServiceImpl.sendMsg` 会发布事件：

```text
MessageSendEvent
```

代码：

```text
applicationEventPublisher.publishEvent(new MessageSendEvent(this, msgId));
```

事件监听器：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/common/event/listener/MessageSendListener.java
```

主要做三件事：

1. 事务提交前发送安全 MQ 消息。
2. 热门群里触发旧 AI 聊天机器人。
3. 尝试给微信推送 @ 消息。

第一点最关键：

```text
mqProducer.sendSecureMsg(MQConstant.SEND_MSG_TOPIC, new MsgSendMessageDTO(msgId), msgId)
```

注意：

- 当前旧 AI 逻辑在这里，只对热门群触发。
- 后续新的 AI 会话洞察不应该复用这个旧机器人逻辑。
- 新 AI 功能更适合作为用户主动触发的 API，而不是每条消息自动触发。

## 7. MQ 消费：更新会话并推送

消费者：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/chat/consumer/MsgSendConsumer.java
```

监听：

```text
MQConstant.SEND_MSG_TOPIC
```

它会：

- 根据 `msgId` 查 `Message`。
- 查消息所在 `Room`。
- 组装 `ChatMessageResp`。
- 更新房间最新消息和活跃时间。
- 更新用户会话列表 `contact`。
- 发送 WebSocket push 消息。

热门群：

- 更新热门群活跃时间。
- 推送给所有在线用户。

普通群：

- 查群成员列表。
- 更新所有群成员的会话时间。
- 推送给群成员。

单聊：

- 查单聊双方。
- 更新双方会话时间。
- 推送给双方。

## 8. 会话列表表

核心实体：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/chat/domain/entity/Contact.java
```

核心表：

```text
contact
```

关键字段：

```text
uid
room_id
read_time
active_time
last_msg_id
```

作用：

- 维护用户自己的会话列表。
- 记录用户在某个 room 里能看到的最后消息。
- 当前 `getMsgPage` 会用 `contact.last_msg_id` 限制被踢出用户可见的最大消息。

这对 AI 权限很重要：

- AI 读取历史消息时，也应该参考类似规则。
- 被移出群的人不应该让 AI 读取他之后无权访问的消息。

## 9. WebSocket 推送

推送入口：

```text
PushService
```

它会发送到：

```text
MQConstant.PUSH_TOPIC
```

最终消费者：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/user/consumer/PushConsumer.java
```

根据推送类型：

- `USER`：推送给指定用户列表。
- `ALL`：推送给所有在线用户。

最终发送：

```text
WebSocketServiceImpl.sendToUid
WebSocketServiceImpl.sendToAllOnline
```

底层通过 Netty channel 发送：

```text
TextWebSocketFrame(JSON)
```

## 10. AI 会话洞察的安全读取点

第一阶段 AI 会话洞察不要插入发消息链路。

推荐做法：

```text
用户主动请求 AI 会话洞察
-> 校验用户是否有权限访问 room
-> 读取 room 最近 N 条可见消息
-> 组装 AI 上下文
-> 生成结构化洞察
-> 记录 AI 调用日志
-> 保存洞察结果
```

不建议第一阶段做：

- 每条消息发送后自动调用 AI。
- 在 `MessageSendListener` 里直接加新 AI 总结。
- 在 `MsgSendConsumer` 里加 AI 调用。
- 让 AI 主动插话。

原因：

- 发消息链路是核心链路，要保持稳定。
- AI 调用慢且可能失败，不应该影响消息发送。
- 用户主动触发更容易做权限、审计和成本控制。

## 11. 后续要补的权限规则

AI 读取消息前，至少要确认：

- `roomId` 存在。
- 当前用户已登录。
- 当前用户是单聊参与者，或群成员，或有权访问热门群。
- 如果用户已被移出群，只能读取其可见范围内的消息。
- 不读取已删除 / 撤回状态不允许展示的消息。

后续可以把这些规则封装成：

```text
RoomAccessService
MessageVisibilityService
```

## 12. 下一步

下一份文档建议写：

```text
docs/modernization/03-login-websocket-flow.md
```

内容：

- 登录 token 从哪里来。
- WebSocket 如何连接。
- WebSocket 如何鉴权。
- 在线用户如何维护。
- 推送消息如何到达前端。
