
# Rofast WebSocket 协议文档

> 目标读者：后端开发者、前端对接开发者

---

## 一、协议概览

Rofast WebSocket (Rofast WS) 是一种基于文本的自定义协议，专为 rofast-modddel 框架设计。相比传统的 JSON 消息格式，Rofast WS 采用结构化的多行文本格式，具备更好的可读性和扩展性。

### 1.1 协议格式

```
rofast-ws <content-type> <body-length>
<type> <msgId> [pending|end]
<event>
<body>
```

### 1.2 字段说明

| 位置 | 字段 | 类型 | 必填 | 说明 |
|------|------|------|------|------|
| 第1行 | `content-type` | String | 是 | 内容类型：`json` / `string` / `binary` / `none` |
| 第1行 | `body-length` | Number | 是 | body 字段的**字符数**（binary 时为字节数） |
| 第2行 | `type` | String | 是 | 消息类型：`ask` / `answer` / `notice` / `ping` / `pong` |
| 第2行 | `msgId` | String | 是 | 消息唯一标识符 |
| 第2行 | `end-flag` | String | 否 | 结束标记：`pending`（默认）/ `end` |
| 第3行 | `event` | String | 条件 | 事件标识符，格式 `modelCode.methodCode`。ping/pong 类型可为空 |
| 第4行+ | `body` | String | 否 | 消息载荷，内容由 `content-type` 决定 |

### 1.3 特殊规则

- **ping/pong 消息**：仅需 2 行即可完成（协议头 + 控制行），无需 event 和 body
- **长度校验**：解码时会校验 `body-length` 与实际 body 字符数是否一致
- **换行符**：统一使用 `\n`（Unix 换行符）

---

## 二、消息类型详解

### 2.1 ping/pong（心跳）

用于连接保活，由框架自动处理。

**ping 消息示例：**
```
rofast-ws none 0
ping cli_12345678 end
```

**pong 消息示例：**
```
rofast-ws none 0
pong srv_87654321 end
```

### 2.2 ask（请求）

客户端向服务端发起请求，期待回复。

**示例：**
```
rofast-ws json 25
ask cli_12345678 pending
web-index-message.send
{"userInput":"你好"}
```

### 2.3 answer（响应）

服务端或客户端对 ask 消息的回复。

**示例：**
```
rofast-ws json 30
answer srv_87654321 end
web-index-message.send
{"status":"success","data":"收到"}
```

**流式响应示例（多条 answer）：**
```
# 第一条（未结束）
rofast-ws json 15
answer srv_87654321 pending
web-index-message.send
{"partial":"第1部分"}
```
```
# 最后一条（结束标记）
rofast-ws json 20
answer srv_87654321 end
web-index-message.send
{"partial":"第2部分"}
```

### 2.4 notice（通知）

单向推送，不期待回复。

**示例：**
```
rofast-ws json 35
notice srv_11111111 end
system.notification
{"message":"系统通知"}
```

---

## 三、协议约束与验证

### 3.1 长度校验

- 框架在编码时计算 `body.length()`（字符数）
- 解码时校验声明长度与实际长度是否一致
- 不一致时抛出 `BusinessException` 异常

### 3.2 类型识别优化

- type 字段位于第二行，便于早期识别消息类型
- 解析完第二行后立即判断是否为 ping/pong，若是则直接返回，无需读取后续内容

### 3.3 必填字段检查

- 非 ping/pong 消息必须有 event 字段
- 所有消息必须有 type、msgId 字段
- content-type、body-length 必须存在于协议头

---

## 四、后端开发指南

### 4.0 端点与握手

启用 `modddels.ws.enabled: true` 后，端点路径为 `/{service}/modddel-ws`（service 为空时为 `/modddel-ws`）。握手复用框架完整鉴权（JWT/签名）；浏览器 `WebSocket` API 无法自定义请求头，可通过 query 参数传递 `token` / `userType` / `lang` / `tntId`。

### 4.1 声明 WS 接口

```java
@WebInterface(name = "消息发送", method = RequestMethod.WS)
public Result<?> send(String body) {
    String userId = ThreadLocalTools.getUserId();
    String sessionId = ThreadLocalTools.getWsSessionId();
    return Result.okWithObj("收到：" + body);
}
```

### 4.2 异步处理

长耗时操作需异步化，避免阻塞连接：

```java
@WebInterface(name = "异步任务", method = RequestMethod.WS)
public Result<?> task(String body) {
    Map<String, String> ctx = ThreadLocalTools.snapshot();

    CompletableFuture.runAsync(() -> {
        ThreadLocalTools.restore(ctx);
        try {
            // 长耗时处理...
            env(IWsClients.class).endAnswer("处理结果");
        } finally {
            ThreadLocalTools.clear();
        }
    });

    return Result.notReturn();
}
```

### 4.3 推送 API

通过 `env(IWsClients.class)` 获取推送能力：

- `endAnswer(data)` - 回复当前消息并结束（自动从 ThreadLocal 取上下文）
- `streamAnswer(data)` - 流式回复的中间帧（一问多答，不结束）
- `notice(sessionId, event, data)` - 向指定连接推送
- `noticeToUser(userId, event, data)` - 向用户所有连接广播
- `ask(sessionId, event, data, handler)` - 向客户端反向请求
- `streamNoticeBinary` / `endNoticeBinary` - 二进制流式推送（如音频帧）

---

## 五、集群支持

### 5.1 消息流转

- **入站**：连接建立在哪台实例，消息天然到达该实例
- **出站**：本节点有连接则直接推送，否则通过 MQ relay 到持有连接的节点
- **广播**：`noticeToUser()` 同时推送到本节点和其他节点

### 5.2 配置要求

```yaml
modddels:
  mq:
    mode: REDIS    # 集群必须启用 Redis 模式
  ws:
    enabled: true
```

---

## 六、常见问题

### 6.1 连接保活

生产环境建议客户端定时发送 `ping` 消息维持连接活跃。

### 6.2 长耗时处理

必须使用异步方式处理耗时操作，避免阻塞连接上其他消息的处理。

### 6.3 错误处理

协议层错误（如长度不匹配、格式错误）会抛出 `BusinessException`，框架会自动记录日志。
