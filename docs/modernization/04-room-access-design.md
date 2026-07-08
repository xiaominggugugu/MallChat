# RoomAccessService 设计

这份文档只解决一个问题：

> AI 读取消息前，怎么判断当前用户能不能看这个 room？

以后你不用打开一堆代码找链路，先看这份。

## 为什么需要它

AI 会话洞察要读取群聊消息。

但聊天记录是隐私数据，不能直接按 `roomId` 查询。

必须先确认：

- 当前用户是谁。
- 当前用户能不能访问这个 room。
- 当前用户最多能看到哪条消息。

否则 AI 可能读到用户无权访问的消息。

## 第一版目标

先设计一个小服务：

```java
public interface RoomAccessService {
    void checkCanReadRoom(Long uid, Long roomId);

    RoomVisibleRange getVisibleRange(Long uid, Long roomId);
}
```

其中：

```java
public class RoomVisibleRange {
    private Long roomId;
    private Long uid;
    private Long maxVisibleMsgId;
}
```

含义：

- `checkCanReadRoom`：无权限就抛异常。
- `getVisibleRange`：告诉后续查询消息时最多能读到哪条消息。
- `maxVisibleMsgId == null`：表示不限制最大消息 id。

## 需要用到的旧表

### room

实体：

```text
Room
```

作用：

- 判断 room 是否存在。
- 判断 room 是群聊还是单聊。
- 判断是否热门全员群。

关键字段：

```text
id
type
hot_flag
last_msg_id
```

### room_friend

实体：

```text
RoomFriend
```

作用：

- 判断单聊双方是谁。
- 判断单聊是否禁用。

关键字段：

```text
room_id
uid1
uid2
status
```

### room_group

实体：

```text
RoomGroup
```

作用：

- 根据 `room_id` 找群。

关键字段：

```text
id
room_id
delete_status
```

### group_member

实体：

```text
GroupMember
```

作用：

- 判断用户是不是群成员。

关键字段：

```text
group_id
uid
role
```

### contact

实体：

```text
Contact
```

作用：

- 判断用户是否有这个会话。
- 判断用户最多能看到哪条消息。

关键字段：

```text
uid
room_id
last_msg_id
```

## 权限规则

### 1. 热门全员群

如果：

```text
room.hot_flag == YES
```

第一版规则：

- 登录用户可读。
- `maxVisibleMsgId = null`。

注意：

- 后续如果有黑名单、封禁、游客限制，再补更细规则。

### 2. 单聊

如果：

```text
room.type == FRIEND
```

需要检查：

- `room_friend` 存在。
- `room_friend.status` 是正常。
- `uid` 等于 `uid1` 或 `uid2`。

可见范围：

- 第一版可以用 `contact.last_msg_id`。
- 如果没有 `contact`，直接认为无权限。

### 3. 普通群聊

如果：

```text
room.type == GROUP
```

需要检查：

- `room_group` 存在。
- `group_member` 中存在 `(group_id, uid)`。

可见范围：

- 当前还在群里：可读最近消息。
- 如果后续支持“被移出群后仍保留历史可见范围”，用 `contact.last_msg_id` 限制最大消息。

第一版简单规则：

- 不是群成员就无权限。
- 是群成员就可以读取最近 N 条正常消息。

## AI 会话洞察怎么用它

AI 读取消息前必须先调用：

```text
RoomAccessService.getVisibleRange(uid, roomId)
```

然后再查消息：

```text
MessageContextLoader.loadRecentMessages(roomId, maxVisibleMsgId, limit)
```

流程：

```text
用户请求 AI 会话洞察
-> RoomAccessService 校验 room 权限
-> MessageContextLoader 读取可见消息
-> PrivacyRedactor 脱敏
-> ModelRouter 选择模型
-> LLM 生成结果
-> Java 校验结构化输出
-> 保存日志和结果
```

## 第一版不要做太复杂

先不做：

- 多租户权限体系。
- 复杂角色权限。
- 企业级 ACL。
- 被踢出群后的精细历史回放。
- 管理员跨群审计。

先做到：

- 不是成员不能读。
- 单聊不是双方不能读。
- 热门群登录用户可读。
- AI 读取消息必须走这个服务。

## 后续可以扩展

后续可以拆成两个服务：

```text
RoomAccessService
MessageVisibilityService
```

区别：

- `RoomAccessService` 判断能不能访问 room。
- `MessageVisibilityService` 判断能看到哪些消息。

等 AI 会话洞察跑通后，再考虑拆。

## 下一步

实现前先做两件事：

1. 继续写登录和 WebSocket 链路文档，确认 `uid` 从哪里来。
2. 设计 `mallchat-ai` 模块边界，确认这个权限服务应该放旧主服务还是新 AI 模块。

当前倾向：

- `RoomAccessService` 放在 `mallchat-chat-server`。
- `mallchat-ai` 不直接查旧业务表。
- `mallchat-ai` 通过接口拿到已经过滤好的消息上下文。
