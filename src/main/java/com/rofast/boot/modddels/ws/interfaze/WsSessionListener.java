package com.rofast.boot.modddels.ws.interfaze;

import com.rofast.boot.common.anno.ModddelInterface;
import org.springframework.web.socket.CloseStatus;

@ModddelInterface
public interface WsSessionListener {

    default void onConnect(String sessionId, String userId) {}

    default void onDisconnect(String sessionId, String userId, CloseStatus status) {}
}
