package com.rofast.boot.controller.support;

import com.alibaba.fastjson.JSON;
import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.common.result.ModddelError;
import com.rofast.boot.common.result.Result;
import com.rofast.boot.env.support.IModddelEnvironment;
import com.rofast.boot.modddels.data.ModddelApiAccessRule;
import com.rofast.boot.modddels.http.ModddelApi;
import com.rofast.boot.modddels.http.support.RequestMethod;
import com.rofast.boot.modddels.ws.interfaze.IWsClients;
import com.rofast.boot.modddels.ws.interfaze.WsSessionListener;
import com.rofast.boot.modddels.ws.support.RofastWs;
import com.rofast.boot.modddels.ws.support.RofastWsFrame;
import com.rofast.boot.tools.Convertor;
import com.rofast.boot.tools.ThreadLocalTools;
import com.rofast.boot.tools.Tools;
import lombok.extern.log4j.Log4j2;
import org.springframework.web.socket.BinaryMessage;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.AbstractWebSocketHandler;
import org.springframework.lang.NonNull;

import java.nio.ByteBuffer;
import java.util.Map;

@Log4j2
@SuppressWarnings({"unchecked"})
public class ModddelWebSocketHandler extends AbstractWebSocketHandler {

    private final IModddelEnvironment env;

    public ModddelWebSocketHandler(IModddelEnvironment env) {
        this.env = env;
    }

    @Override
    protected void handleTextMessage(@NonNull WebSocketSession session, @NonNull TextMessage message) {
        try {
            String rawPayload = message.getPayload();
            
            ThreadLocalTools.restore((Map<String, String>) session.getAttributes().get("ctx"));
            ThreadLocalTools.setWsSessionId(session.getId());

            RofastWsFrame frame = RofastWs.decode(rawPayload);
            routeFrame(session, frame, null);
        } catch (Exception e) {
            log.error("WS消息处理失败: {}", e.getMessage(), e);
            try {
                RofastWsFrame errorFrame = RofastWs.createAnswerJson(
                        ThreadLocalTools.getWsEvent(),
                        ThreadLocalTools.getWsMessageId(),
                        JSON.toJSONString(Result.serverError(e.getCause() != null ? e.getCause().getMessage() : e.getMessage())),
                        true);
                session.sendMessage(new TextMessage(RofastWs.encode(errorFrame)));
            } catch (Exception ex) {
                log.error("WS错误响应发送失败: {}", ex.getMessage());
            }
        } finally {
            ThreadLocalTools.clearSnapshot();
        }
    }

    @Override
    protected void handleBinaryMessage(@NonNull WebSocketSession session, @NonNull BinaryMessage message) {
        try {
            ByteBuffer buffer = message.getPayload();
            byte[] data = new byte[buffer.remaining()];
            buffer.get(data);

            ThreadLocalTools.restore((Map<String, String>) session.getAttributes().get("ctx"));
            ThreadLocalTools.setWsSessionId(session.getId());

            RofastWsFrame frame = RofastWs.decodeBinary(data);
            routeFrame(session, frame, frame.getBinaryBody());
        } catch (Exception e) {
            log.error("WS二进制消息处理失败: {}", e.getMessage(), e);
            try {
                RofastWsFrame errorFrame = RofastWs.createAnswerJson(
                        ThreadLocalTools.getWsEvent(),
                        ThreadLocalTools.getWsMessageId(),
                        JSON.toJSONString(Result.serverError(e.getCause() != null ? e.getCause().getMessage() : e.getMessage())),
                        true);
                session.sendMessage(new TextMessage(RofastWs.encode(errorFrame)));
            } catch (Exception ex) {
                log.error("WS二进制错误响应发送失败: {}", ex.getMessage());
            }
        } finally {
            ThreadLocalTools.clearSnapshot();
        }
    }

    /**
     * 公共路由逻辑：文本帧和二进制帧共用
     * @param param 文本帧传解析后的对象，二进制帧传 byte[]
     */
    private void routeFrame(WebSocketSession session, RofastWsFrame frame, Object param) {
        try {
            String id = frame.getMsgId();
            if (Tools.isEmpty(id)) {
                log.warn("WS消息缺少msgId字段, sessionId={}", session.getId());
            }
            ThreadLocalTools.setWsMessageId(id);

            String type = frame.getType();
            if ("ping".equals(type)) {
                RofastWsFrame pong = RofastWs.createPong(id);
                session.sendMessage(new TextMessage(RofastWs.encode(pong)));
                return;
            }
            if ("pong".equals(type)) {
                log.warn("WS收到pong: sessionId={},按照协议，服务端应答pong，客户端无权发起pong", session.getId());
                return;
            }

            if ("answer".equals(type)) {
                IWsClients ws = env.envImpl(IWsClients.class);
                var handler = frame.isEnd()
                        ? ws.removeHandler(id)
                        : ws.getHandler(id);

                if (handler != null) {
                    handler.accept(frame.getBody());
                } else {
                    log.warn("WS收到无处理器的answer(疑似对answer的answer, 协议违规): id={}, event={}, sessionId={}",
                            id, frame.getEvent(), session.getId());
                }
                return;
            }

            String event = frame.getEvent();
            if (Tools.isEmpty(event)) {
                log.warn("WS消息缺少event字段, sessionId={}", session.getId());
                return;
            }
            ThreadLocalTools.setWsEvent(event);
            ThreadLocalTools.setWsEndFlag(frame.isEnd());

            String[] parts = event.split("\\.");
            if (parts.length < 2) {
                log.warn("WS event格式错误, 应为modelCode.method: {}", event);
                return;
            }
            String modelCode = parts[parts.length - 2];
            String methodCode = parts[parts.length - 1];

            String path = "/modddel-ws/" + modelCode + "/" + methodCode;
            var api = env.env(ModddelApi.class).gainApi("WS", path);

            env.env(ModddelApiAccessRule.class).checkAccess(modelCode, RequestMethod.WS, Tools.camelToKebab(methodCode));

            String checkType = api.getCheckType();
            if ("INNER".equals(checkType)) {
                throw new BusinessException(ModddelError.UNAUTHORIZED, "内部接口禁止外部访问");
            }
            if ("FORBIDDEN".equals(checkType)) {
                throw new BusinessException(ModddelError.UNAUTHORIZED, "接口禁止访问");
            }
            if (("LOGIN".equals(checkType) || "BOTH".equals(checkType))
                    && Tools.isEmpty(ThreadLocalTools.getUserId())) {
                throw new BusinessException(ModddelError.UNAUTHORIZED, "需要登录认证");
            }

            var modelEnv = env.env(modelCode);

            Object returnValue;
            if (api.getMethod().getParameterCount() == 0) {
                returnValue = api.getMethod().invoke(modelEnv);
            } else {
                Object methodParam;
                if (param instanceof byte[]) {
                    // 二进制帧：直接传 byte[]
                    methodParam = param;
                } else {
                    // 文本帧：解析 JSON/string
                    methodParam = Convertor.parsePostParam(api.getParamType(), api.getParamCode(), frame.getBody());
                }
                returnValue = api.getMethod().invoke(modelEnv, methodParam);
            }

            if (returnValue instanceof Result<?> result && !Boolean.TRUE.equals(result.getNotReturn())) {
                if (returnValue instanceof byte[] binaryResult) {
                    // 二进制响应
                    RofastWsFrame response = RofastWs.createAnswerBinary(event, id, binaryResult, true);
                    session.sendMessage(new BinaryMessage(RofastWs.encodeBinary(response)));
                } else {
                    // 文本响应
                    RofastWsFrame response = RofastWs.createAnswerJson(
                            event, id,
                            JSON.toJSONString(returnValue),
                            true);
                    session.sendMessage(new TextMessage(RofastWs.encode(response)));
                }
            }
        } catch (Exception e) {
            log.error("WS路由处理失败: {}", e.getMessage(), e);
            throw new BusinessException("WS路由处理失败: " + e.getMessage());
        }
    }

    @Override
    public void afterConnectionEstablished(@NonNull WebSocketSession session) {
        env.envImpl(IWsClients.class).addSession(session.getId(), session);
        String userId = (String) session.getAttributes().get("userId");
        log.info("WS连接建立, sessionId={}, userId={}", session.getId(), userId);
        WsSessionListener listener = env.envImplOrNull(WsSessionListener.class);
        if (listener != null) {
            try {
                listener.onConnect(session.getId(), userId);
            } catch (Exception e) {
                log.error("WsSessionListener.onConnect回调异常: {}", e.getMessage(), e);
            }
        }
    }

    @Override
    public void afterConnectionClosed(@NonNull WebSocketSession session, @NonNull CloseStatus status) {
        String userId = (String) session.getAttributes().get("userId");
        env.envImpl(IWsClients.class).removeSession(session.getId());
        log.info("WS连接关闭, sessionId={}, status={}", session.getId(), status);
        WsSessionListener listener = env.envImplOrNull(WsSessionListener.class);
        if (listener != null) {
            try {
                listener.onDisconnect(session.getId(), userId, status);
            } catch (Exception e) {
                log.error("WsSessionListener.onDisconnect回调异常: {}", e.getMessage(), e);
            }
        }
    }
}
