// D:\java\rofast-boot\src\main\java\com\rofast\boot\modddels\ws\IWsClients.java
package com.rofast.boot.modddels.ws.interfaze;

import com.rofast.boot.common.anno.ModddelInterface;

import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;

/**
 * WebSocket 客户端推送接口。
 * <p>
 * 设计意图：服务端通过此接口向客户端发送 WS 消息，覆盖四种通信场景：
 * <ul>
 *   <li>{@link #endAnswer/streamAnswer} — 回复客户端的 ask（一问一答 / 一问多答）</li>
 *   <li>{@link #notice} — 向指定连接推送通知（精确投递）</li>
 *   <li>{@link #noticeToUser} — 向用户所有连接广播（多端同步）</li>
 *   <li>{@link #ask} — 向客户端发起反向请求（需要用户确认/补充信息）</li>
 * </ul>
 * 通过 env(WsClients.class) 获取实例。
 */
@ModddelInterface
public interface IWsClients {

    // ==================== 连接管理（框架内部调用） ====================

    void addSession(String sessionId, Object session);

    void removeSession(String sessionId);

    Consumer<String> getHandler(String requestId);

    // ==================== 消息发送（业务开发者调用） ====================

    /**
     * 回复当前 WS 消息（end=true，一问一答）。
     * 自动使用当前 ThreadLocal 中的 sessionId、messageId、event。
     * 仅在 WS 方法处理上下文中可用。
     */
    void endAnswer(Object data);

    void streamAnswer(Object data);

    /**
     * 向指定连接回复消息（end=true，一问一答）。
     *
     * @param sessionId 目标连接 ID
     * @param eventId   事件标识
     * @param msgId     消息 ID
     * @param data      消息载荷
     */
    void endAnswer(String sessionId, String eventId, String msgId, Object data);

    /**
     * 向指定连接回复消息（end=false，一问多答中的中间消息，handler 保留）。
     *
     * @param sessionId 目标连接 ID
     * @param eventId   事件标识
     * @param msgId     消息 ID
     * @param data      消息载荷
     */
    void streamAnswer(String sessionId, String eventId, String msgId, Object data);

    /**
     * 向指定连接推送通知（fire-and-forget）。
     *
     * @param sessionId 目标连接 ID
     * @param event     事件标识
     * @param data      消息载荷
     */
    void notice(String sessionId, String event, Object data);

    /**
     * 向指定连接推送流式二进制通知（endFlag=pending，中间帧）。
     * 同一音频流的所有帧应共享同一个 msgId。
     *
     * @param sessionId 目标连接 ID
     * @param event     事件标识
     * @param msgId     消息 ID（同一流内保持不变）
     * @param data      二进制数据
     */
    void streamNoticeBinary(String sessionId, String event, String msgId, byte[] data);

    /**
     * 向指定连接推送流式二进制通知的最后一帧（endFlag=end）。
     *
     * @param sessionId 目标连接 ID
     * @param event     事件标识
     * @param msgId     消息 ID
     * @param data      二进制数据
     */
    void endNoticeBinary(String sessionId, String event, String msgId, byte[] data);

    /**
     * 向指定用户的所有连接广播通知。
     * 若该用户有多个 WS 连接（多标签页、多设备），全部收到。
     *
     * @param userId 目标用户 ID
     * @param event  事件标识
     * @param data   消息载荷
     */
    void noticeToUser(String userId, String event, Object data);

    /**
     * 向客户端发起反向请求，客户端回复后触发 handler 回调。
     *
     * @param sessionId 目标连接 ID
     * @param event     事件标识（建议与客户端路由的 event 命名空间隔离）
     * @param data      请求数据
     * @param handler   客户端回复后的回调
     */
    void ask(String sessionId, String event, Object data, Consumer<String> handler);

    Consumer<String> removeHandler(String requestId);

    /**
     * 获取指定用户在本节点的所有 sessionId。
     */
    Set<String> getSessions(String userId);
}