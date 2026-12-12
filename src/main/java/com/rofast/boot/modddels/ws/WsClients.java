package com.rofast.boot.modddels.ws;

import com.alibaba.fastjson.JSON;
import com.alibaba.fastjson.TypeReference;
import com.rofast.boot.common.anno.Comment;
import com.rofast.boot.common.anno.DomainEntity;
import com.rofast.boot.common.anno.Id;
import com.rofast.boot.common.anno.Tenant;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.common.exceptions.ParamLackException;
import com.rofast.boot.core.redis.RedisStringModddel;
import com.rofast.boot.modddels.data.interfaze.IdSnowflakeGenerator;
import com.rofast.boot.modddels.env.support.IdSource;
import com.rofast.boot.modddels.mq.interfaze.ModddelMq;
import com.rofast.boot.modddels.ws.interfaze.IWsClients;
import com.rofast.boot.modddels.ws.support.RofastWs;
import com.rofast.boot.modddels.ws.support.RofastWsFrame;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.tools.ThreadLocalTools;
import com.rofast.boot.tools.Tools;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.AllArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

@EqualsAndHashCode(callSuper = true)
@Data
@NoArgsConstructor
@AllArgsConstructor
@Log4j2
@Tenant(false)
@DomainEntity(code = "modddel-ws-client", name = "WS客户端")
public class WsClients extends RedisStringModddel<WsClients> implements IWsClients {

    @Comment("会话ID")
    @Id(from = IdSource.EXTERNAL)
    protected String id;

    @StringField(name = "用户ID")
    private String userId;

    @StringField(name = "工作节点ID")
    private String workerId;

    @StringField(name = "连接时间")
    private String connectedAt;

    private static final String RELAY_SESSION = "ws:relay:session";
    private static final String RELAY_USER = "ws:relay:user";

    private static final ConcurrentHashMap<String, WebSocketSession> localSessions = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Set<String>> localUserSessions = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Consumer<String>> pendingHandlers = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Set<String>> sessionPendingRequests = new ConcurrentHashMap<>();

    // ==================== 生命周期 ====================

    @Override
    public void runAfterRegister() {
        subscribeRelaySession();
        subscribeRelayUser();
    }

    private void subscribeRelaySession() {
        ModddelMq mq = this.envImplOrNull(ModddelMq.class);
        if (mq == null) {
            log.warn("MQ未启用，ws:relay:session订阅跳过，集群模式下跨节点消息将无法投递");
            return;
        }
        try {
            mq.subscribe(RELAY_SESSION, payload -> {
                try {
                    Map<String, Object> data = JSON.parseObject(payload, new TypeReference<Map<String, Object>>(){});
                    if (isSelf(data)) return;
                    String sessionId = (String) data.get("sessionId");
                    if (hasLocalSession(sessionId)) {
                        String protocolText = (String) data.get("protocolText");
                        if (protocolText != null) {
                            deliverLocal(sessionId, new TextMessage(protocolText));
                        }
                    }
                } catch (Exception e) {
                    log.warn("WS relay:session处理失败: {}", e.getMessage());
                }
            });
            log.info("WS relay:session订阅已注册, worker-id={}", currentWorkerId());
        } catch (Exception e) {
            log.warn("WS relay:session订阅注册失败: {}", e.getMessage());
        }
    }

    private void subscribeRelayUser() {
        ModddelMq mq = this.envImplOrNull(ModddelMq.class);
        if (mq == null) {
            log.warn("MQ未启用，ws:relay:user订阅跳过，集群模式下用户广播将无法投递");
            return;
        }
        try {
            mq.subscribe(RELAY_USER, payload -> {
                try {
                    Map<String, Object> data = JSON.parseObject(payload, new TypeReference<Map<String, Object>>(){});
                    if (isSelf(data)) return;
                    String targetUserId = (String) data.get("userId");
                    String protocolText = (String) data.get("protocolText");
                    if (protocolText != null) {
                        Set<String> sessions = localUserSessions.get(targetUserId);
                        if (sessions != null) {
                            for (String sessionId : sessions) {
                                deliverLocal(sessionId, new TextMessage(protocolText));
                            }
                        }
                    }
                } catch (Exception e) {
                    log.warn("WS relay:user处理失败: {}", e.getMessage());
                }
            });
            log.info("WS relay:user订阅已注册, worker-id={}", currentWorkerId());
        } catch (Exception e) {
            log.warn("WS relay:user订阅注册失败: {}", e.getMessage());
        }
    }

    // ==================== 连接管理 ====================

    @Override
    public void addSession(String sessionId, Object session) {
        WebSocketSession wsSession = (WebSocketSession) session;
        localSessions.put(sessionId, wsSession);
        String userId = (String) wsSession.getAttributes().get("userId");
        if (userId != null) {
            localUserSessions.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(sessionId);
        }
    }

    public static void bindUser(String sessionId, String userId) {
        WebSocketSession session = localSessions.get(sessionId);
        if (session != null) {
            session.getAttributes().put("userId", userId);
        }
        localUserSessions.computeIfAbsent(userId, k -> ConcurrentHashMap.newKeySet()).add(sessionId);
    }

    @Override
    @SuppressWarnings("resource")
    public void removeSession(String sessionId) {
        localSessions.remove(sessionId);
        localUserSessions.forEach((userId, sessions) -> {
            sessions.remove(sessionId);
            if (sessions.isEmpty()) {
                localUserSessions.remove(userId);
            }
        });
        Set<String> requestIds = sessionPendingRequests.remove(sessionId);
        if (requestIds != null) {
            for (String requestId : requestIds) {
                pendingHandlers.remove(requestId);
            }
        }
    }

    public static String currentWorkerId() {
        return SpringUtils.getProperty("modddels.snowflake.worker-id");
    }

    // ==================== API 方法 ====================

    @Override
    public void endAnswer(Object data) {
        endAnswer(ThreadLocalTools.getWsSessionId(),
                ThreadLocalTools.getWsEvent(),
                ThreadLocalTools.getWsMessageId(), data);
    }

    @Override
    public void streamAnswer(Object data) {
        streamAnswer(ThreadLocalTools.getWsSessionId(),
                ThreadLocalTools.getWsEvent(),
                ThreadLocalTools.getWsMessageId(), data);
    }

    @Override
    public void endAnswer(String sessionId, String eventId, String msgId, Object data) {
        if (Tools.anyEmpty(sessionId, eventId, msgId)) {
            throw new ParamLackException("endAnswer: sessionId、eventId、msgId均不能为空");
        }
        String bodyJson = data != null ? JSON.toJSONString(data) : "";
        RofastWsFrame frame = RofastWs.createAnswerJson(eventId, msgId, bodyJson, true);
        deliverLocal(sessionId, new TextMessage(RofastWs.encode(frame)));
    }

    @Override
    public void streamAnswer(String sessionId, String eventId, String msgId, Object data) {
        if (Tools.anyEmpty(sessionId, eventId, msgId)) {
            throw new ParamLackException("streamAnswer: sessionId、eventId、msgId均不能为空");
        }
        String bodyJson = data != null ? JSON.toJSONString(data) : "";
        RofastWsFrame frame = RofastWs.createAnswerJson(eventId, msgId, bodyJson, false);
        deliverLocal(sessionId, new TextMessage(RofastWs.encode(frame)));
    }

    @Override
    public void notice(String sessionId, String event, Object data) {
        String bodyJson = data != null ? JSON.toJSONString(data) : "";
        RofastWsFrame frame = RofastWs.createNoticeJson(event, bodyJson);
        deliverLocal(sessionId, new TextMessage(RofastWs.encode(frame)));
    }

    @Override
    public void streamNoticeBinary(String sessionId, String event, String msgId, byte[] data) {
        RofastWsFrame frame = RofastWs.createNoticeBinary(event, msgId, data, false);
        deliverLocalBinary(sessionId, new BinaryMessage(RofastWs.encodeBinary(frame)));
    }

    @Override
    public void endNoticeBinary(String sessionId, String event, String msgId, byte[] data) {
        RofastWsFrame frame = RofastWs.createNoticeBinary(event, msgId, data, true);
        deliverLocalBinary(sessionId, new BinaryMessage(RofastWs.encodeBinary(frame)));
    }

    public void noticeToUser(String userId, String event, Object data) {
        String bodyJson = data != null ? JSON.toJSONString(data) : "";
        RofastWsFrame frame = RofastWs.createNoticeJson(event, bodyJson);
        String protocolText = RofastWs.encode(frame);
        broadcastToUser(userId, protocolText);
    }

    public void ask(String sessionId, String event, Object data, Consumer<String> handler) {
        String requestId = "srv_" + this.envImpl(IdSnowflakeGenerator.class).nextId();
        pendingHandlers.put(requestId, handler);
        sessionPendingRequests.computeIfAbsent(sessionId, k -> ConcurrentHashMap.newKeySet()).add(requestId);
        
        String bodyJson = data != null ? JSON.toJSONString(data) : "";
        RofastWsFrame frame = RofastWs.createAskJson(event, requestId, bodyJson);
        String protocolText = RofastWs.encode(frame);
        doSend(sessionId, protocolText);
    }

    public Set<String> getSessions(String userId) {
        Set<String> sessions = localUserSessions.get(userId);
        return sessions != null ? Set.copyOf(sessions) : Set.of();
    }

    // ==================== 内部方法 ====================

    @Override
    public Consumer<String> removeHandler(String requestId) {
        Consumer<String> handler = pendingHandlers.remove(requestId);
        if (handler != null) {
            sessionPendingRequests.forEach((sessionId, requestIds) -> requestIds.remove(requestId));
        }
        return handler;
    }

    @Override
    public Consumer<String> getHandler(String requestId) {
        return pendingHandlers.get(requestId);
    }

    public static boolean hasLocalSession(String sessionId) {
        WebSocketSession session = localSessions.get(sessionId);
        return session != null && session.isOpen();
    }

    public static void deliverLocal(String sessionId, TextMessage msg) {
        WebSocketSession session = localSessions.get(sessionId);
        if (session != null && session.isOpen()) {
            try {
                String payload = msg.getPayload();
                RofastWsFrame f = RofastWs.decode(payload);
                if (!"pong".equals(f.getType())) {
//                    log.info("[rofastWs] vvv {} {} {} | {} | {}",
//                            f.getType(), f.getMsgId(), f.getEndFlag(),
//                            f.getEvent(), Tools.subStr(f.getBody(), 100));
                }
                session.sendMessage(msg);
            } catch (Exception e) {
                log.error("WS消息发送失败, sessionId={}: {}", sessionId, e.getMessage(), e);
            }
        }
    }

    public static void deliverLocalBinary(String sessionId, BinaryMessage msg) {
        WebSocketSession session = localSessions.get(sessionId);
        if (session != null && session.isOpen()) {
            try {
                session.sendMessage(msg);
            } catch (Exception e) {
                log.error("WS二进制消息发送失败, sessionId={}: {}", sessionId, e.getMessage(), e);
            }
        }
    }

    private void doSend(String sessionId, String protocolText) {
        if (hasLocalSession(sessionId)) {
            deliverLocal(sessionId, new TextMessage(protocolText));
        } else {
            relayToCluster(sessionId, protocolText);
        }
    }

    private void relayToCluster(String sessionId, String protocolText) {
        ModddelMq mq = this.envImplOrNull(ModddelMq.class);
        if (mq == null) {
            log.warn("MQ未启用，无法跨节点路由, sessionId={}", sessionId);
            return;
        }
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("sessionId", sessionId);
            payload.put("protocolText", protocolText);
            payload.put("src", currentWorkerId());
            mq.publish(RELAY_SESSION, JSON.toJSONString(payload));
        } catch (Exception e) {
            log.error("WS跨节点路由失败, sessionId={}: {}", sessionId, e.getMessage(), e);
        }
    }

    private void broadcastToUser(String userId, String protocolText) {
        Set<String> local = localUserSessions.get(userId);
        if (local != null) {
            for (String sessionId : local) {
                deliverLocal(sessionId, new TextMessage(protocolText));
            }
        }
        ModddelMq mq = this.envImplOrNull(ModddelMq.class);
        if (mq == null) {
            log.warn("MQ未启用，用户广播仅限本节点, userId={}", userId);
            return;
        }
        try {
            Map<String, Object> payload = new HashMap<>();
            payload.put("userId", userId);
            payload.put("protocolText", protocolText);
            payload.put("src", currentWorkerId());
            mq.publish(RELAY_USER, JSON.toJSONString(payload));
        } catch (Exception e) {
            log.error("WS用户广播失败, userId={}: {}", userId, e.getMessage(), e);
        }
    }

    private static boolean isSelf(Map<String, Object> data) {
        String src = (String) data.get("src");
        return currentWorkerId().equals(src);
    }

    @Override
    protected long redisExpire() {
        return 0;
    }
}
