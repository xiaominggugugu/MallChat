# 登录与 WebSocket 链路

这份文档记录旧 MallChat 的登录、HTTP 鉴权、WebSocket 鉴权和推送链路。

目的：

- 后续做个人工作台时，知道“当前用户是谁”。
- 后续做 AI 会话洞察时，知道如何做权限判断。
- 后续做 WebSocket AI 通知时，知道消息怎么推给用户。

## 总览

当前系统有两套身份入口：

```text
HTTP API:
Authorization: Bearer token
-> TokenInterceptor 校验
-> CollectorInterceptor 写入 RequestHolder
-> Controller 通过 RequestHolder 获取 uid

WebSocket:
连接 ws://host:8090/?token=xxx
或先请求登录二维码
-> Netty 保存 channel
-> 微信扫码 / 授权
-> 生成 token
-> WebSocket 登录成功
-> 后续通过 uid 推送消息
```

## 1. Token 生成

文件：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/user/service/impl/LoginServiceImpl.java
mallchat-chat-server/src/main/java/com/abin/mallchat/common/common/utils/JwtUtils.java
```

登录成功时调用：

```text
LoginService.login(uid)
```

流程：

```text
根据 uid 拼 Redis key
-> 如果 Redis 已有 token，直接返回
-> 如果没有，创建 JWT
-> Redis 保存 token，有效期 5 天
-> 返回 token
```

JWT 里只存：

```text
uid
createTime
```

真正判断 token 是否有效，不只看 JWT 签名，还会看 Redis 中保存的 token 是否一致。

这意味着：

- Redis 是登录态中心。
- 同一个 uid 当前只有一个有效 token。
- 服务重启不影响 token，但 Redis 丢失会导致登录态失效。

## 2. HTTP 鉴权

文件：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/common/intecepter/TokenInterceptor.java
```

请求头：

```text
Authorization: Bearer <token>
```

流程：

```text
读取 Authorization
-> 提取 Bearer token
-> loginService.getValidUid(token)
-> token 有效则把 uid 放到 request attribute
-> token 无效且不是 public 接口则返回 401
```

公开接口规则：

```text
/capi/**/public/**
```

也就是路径第 4 段是 `public`。

## 3. RequestHolder

文件：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/common/intecepter/CollectorInterceptor.java
mallchat-chat-server/src/main/java/com/abin/mallchat/common/common/utils/RequestHolder.java
```

`CollectorInterceptor` 会收集：

```text
uid
ip
```

然后放进：

```text
RequestHolder
```

业务代码里常见写法：

```text
RequestHolder.get().getUid()
```

AI 功能如果是 HTTP 接口触发，也应该从这里获取当前用户。

## 4. WebSocket 服务启动

文件：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/websocket/NettyWebSocketServer.java
```

端口：

```text
8090
```

路径：

```text
/
```

启动方式：

```text
Spring 启动后 @PostConstruct 自动启动 Netty Server
```

Pipeline 里有：

- `IdleStateHandler`
- `HttpServerCodec`
- `ChunkedWriteHandler`
- `HttpObjectAggregator`
- `HttpHeadersHandler`
- `WebSocketServerProtocolHandler`
- `NettyWebSocketServerHandler`

30 秒没有读事件会断开连接。

## 5. WebSocket 握手时提取 token 和 ip

文件：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/websocket/HttpHeadersHandler.java
```

连接时支持从 URL query 里拿 token：

```text
ws://host:8090/?token=xxx
```

它会把 token 保存到 Netty channel 属性：

```text
NettyUtil.TOKEN
```

也会保存 ip：

```text
NettyUtil.IP
```

如果有 `X-Real-IP`，优先用它。

否则用远端地址。

## 6. WebSocket 连接与自动鉴权

文件：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/websocket/NettyWebSocketServerHandler.java
mallchat-chat-server/src/main/java/com/abin/mallchat/common/user/service/impl/WebSocketServiceImpl.java
```

握手完成后：

```text
webSocketService.connect(channel)
```

如果连接 URL 里带了 token：

```text
webSocketService.authorize(channel, new WSAuthorize(token))
```

鉴权流程：

```text
loginService.verify(token)
-> token 有效
-> 查询 User
-> loginSuccess(channel, user, token)
```

登录成功后：

- 把 channel 绑定到 uid。
- 把 uid 写入 `NettyUtil.UID`。
- 返回登录成功消息给前端。
- 如果用户之前不在线，发布用户上线事件。

## 7. WebSocket 扫码登录

如果 WebSocket 连接时没有 token，前端可以发送：

```json
{"type": 1}
```

含义：

```text
请求登录二维码
```

处理流程：

```text
NettyWebSocketServerHandler.channelRead0
-> WSReqTypeEnum.LOGIN
-> webSocketService.handleLoginReq(channel)
```

`handleLoginReq` 会：

```text
生成 loginCode
-> 把 loginCode 和 channel 存到本机 WAIT_LOGIN_MAP
-> 调微信接口生成二维码
-> 通过 WebSocket 返回二维码
```

## 8. 微信扫码到登录成功

相关文件：

```text
mallchat-chat-server/src/main/java/com/abin/mallchat/common/user/service/WxMsgService.java
mallchat-chat-server/src/main/java/com/abin/mallchat/common/user/consumer/ScanSuccessConsumer.java
mallchat-chat-server/src/main/java/com/abin/mallchat/common/user/consumer/MsgLoginConsumer.java
```

用户扫码后：

```text
WxMsgService.scan
```

如果用户已经注册：

```text
发送 LOGIN_MSG_TOPIC
```

如果用户未注册或缺少头像昵称：

```text
先注册 openId
-> Redis 保存 openId 和 loginCode 的关系
-> 发送 SCAN_MSG_TOPIC 通知前端扫码成功
-> 给用户返回微信授权链接
```

用户授权回调：

```text
WxPortalController.callBack
-> WxMsgService.authorize
-> 更新用户头像昵称
-> 找到 openId 对应 loginCode
-> 发送 LOGIN_MSG_TOPIC
```

`MsgLoginConsumer` 收到登录消息后：

```text
webSocketService.scanLoginSuccess(loginCode, uid)
```

它会：

```text
在 WAIT_LOGIN_MAP 找到对应 channel
-> loginService.login(uid) 生成或复用 token
-> loginSuccess(channel, user, token)
-> WebSocket 返回登录成功
```

## 9. 在线连接维护

文件：

```text
WebSocketServiceImpl
```

核心内存结构：

```text
WAIT_LOGIN_MAP
ONLINE_WS_MAP
ONLINE_UID_MAP
```

含义：

```text
WAIT_LOGIN_MAP: loginCode -> channel
ONLINE_WS_MAP: channel -> channel 扩展信息
ONLINE_UID_MAP: uid -> channel 列表
```

为什么 uid 对应 channel 列表：

- 同一个用户可能多个浏览器 / 多个设备在线。

断开连接时：

```text
webSocketService.removed(channel)
```

会：

- 从在线 map 删除 channel。
- 如果该 uid 所有 channel 都离线，发布用户下线事件。

## 10. WebSocket 推送如何到达用户

消息发送链路里最终会调用：

```text
PushService.sendPushMsg
```

然后进入：

```text
MQConstant.PUSH_TOPIC
```

消费者：

```text
PushConsumer
```

推送类型：

```text
USER: 推给指定用户
ALL: 推给所有在线用户
```

最终：

```text
WebSocketServiceImpl.sendToUid
WebSocketServiceImpl.sendToAllOnline
```

底层发送：

```text
channel.writeAndFlush(new TextWebSocketFrame(JSON))
```

## 11. 对 AI 功能的影响

后续 AI 会话洞察和个人工作台都要依赖当前用户身份。

HTTP AI 接口：

- 从 `RequestHolder.get().getUid()` 获取当前用户。
- 调用前必须校验用户是否有权限访问 room 或个人数据。

WebSocket AI 推送：

- 如果 AI 结果需要异步通知用户，可以复用 `PushService`。
- 推送目标应该是触发 AI 的用户，或有权限看到结果的群成员。

个人工作台：

- 当前用户身份来自 HTTP token。
- 只能聚合当前用户参与的会话、@ 消息、待办候选。

## 12. 后续改造提醒

现在的登录鉴权有几个后续可以优化的点：

- token 只存 uid，权限信息每次从服务查询。
- Redis 是 token 有效性的中心。
- WebSocket URL query 传 token 可用，但后续可以考虑更安全的鉴权方式。
- `WAIT_LOGIN_MAP` 是本机内存，所以扫码登录依赖 MQ 广播让对应机器处理。
- AI 功能不要绕过 `RequestHolder` 和权限校验。

## 13. 下一步

下一步建议：

```text
设计 mallchat-ai 模块边界
```

建议文件：

```text
docs/modernization/04-ai-module-boundary.md
```

重点回答：

- `mallchat-ai` 放什么。
- `mallchat-ai` 不放什么。
- 它如何读取消息。
- 它如何做权限校验。
- 它如何从 mock AI 过渡到 Spring AI。
