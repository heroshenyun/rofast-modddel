package com.rofast.boot.controller.support;

import com.rofast.boot.env.support.IModddelEnvironment;
import com.rofast.boot.modddels.http.ModddelAuth;
import com.rofast.boot.modddels.http.support.AuthOption;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.tools.ThreadLocalTools;
import com.rofast.boot.tools.Tools;
import lombok.extern.log4j.Log4j2;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.lang.NonNull;
import org.springframework.lang.Nullable;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Log4j2
public class WsAuthInterceptor implements HandshakeInterceptor {

    private final IModddelEnvironment env;

    public WsAuthInterceptor(IModddelEnvironment env) {
        this.env = env;
    }

    @Override
    public boolean beforeHandshake(@NonNull ServerHttpRequest request, @NonNull ServerHttpResponse response,
                                   @NonNull WebSocketHandler wsHandler, @NonNull Map<String, Object> attributes) {
        if (!(request instanceof ServletServerHttpRequest servletRequest)) {
            log.warn("WS握手失败：非Servlet请求, uri={}", request.getURI());
            return false;
        }
        var httpRequest = servletRequest.getServletRequest();
        String ip = com.rofast.boot.tools.NetTools.getIpAddr(httpRequest);
        log.info("WS握手请求: uri={}, ip={}, queryString={}", httpRequest.getRequestURI(), ip, httpRequest.getQueryString());

        var authRequest = wrapWithQueryHeaders(httpRequest);

        var auth = env.env(ModddelAuth.class);
        String allowUsers = SpringUtils.getProperty("modddels.ws.auth.allow-users");
        if (allowUsers == null) {
            log.error("WS握手失败：未配置 modddels.ws.auth.allow-users, ip={}", ip);
            return false;
        }
        try {
            auth.authHandler(AuthOption.BOTH, allowUsers.split(","), authRequest, null);
        } catch (Exception e) {
            log.warn("WS握手鉴权失败: ip={}, reason={}", ip, e.getMessage());
            ThreadLocalTools.clear();
            return false;
        }

        ThreadLocalTools.set(ThreadLocalTools.Modddel_IP, ip);

        Map<String, String> ctx = ThreadLocalTools.snapshot();
        attributes.put("ctx", ctx);
        String userId = ctx.get(ThreadLocalTools.MODDDEL_USER_ID);
        if (!Tools.isEmpty(userId)) {
            attributes.put("userId", userId);
        }
        ThreadLocalTools.clear();
        return true;
    }

    @Override
    public void afterHandshake(@NonNull ServerHttpRequest request, @NonNull ServerHttpResponse response,
                               @NonNull WebSocketHandler wsHandler, @Nullable Exception exception) {
    }

    private HttpServletRequest wrapWithQueryHeaders(HttpServletRequest request) {
        Map<String, String> headerOverrides = new HashMap<>();

        String token = request.getParameter("token");
        if (token != null && request.getHeader("User-Token") == null) {
            headerOverrides.put("user-token", token);
        }

        String userType = request.getParameter("userType");
        if (userType != null && request.getHeader("User-Type") == null) {
            headerOverrides.put("user-type", userType);
        }

        String lang = request.getParameter("lang");
        if (lang != null && request.getHeader("User-Lang") == null) {
            headerOverrides.put("user-lang", lang);
        }

        String tntId = request.getParameter("tntId");
        if (tntId != null && request.getHeader("X-Tenant-ID") == null) {
            headerOverrides.put("x-tenant-id", tntId);
        }

        if (headerOverrides.isEmpty()) {
            return request;
        }
        return new HeaderDecoratedRequest(request, headerOverrides);
    }

    private static class HeaderDecoratedRequest extends HttpServletRequestWrapper {
        private final Map<String, String> extraHeaders;

        public HeaderDecoratedRequest(HttpServletRequest request, Map<String, String> extraHeaders) {
            super(request);
            this.extraHeaders = extraHeaders;
        }

        @Override
        public String getHeader(String name) {
            String value = extraHeaders.get(name.toLowerCase());
            return value != null ? value : super.getHeader(name);
        }

        @Override
        public java.util.Enumeration<String> getHeaders(String name) {
            String value = extraHeaders.get(name.toLowerCase());
            if (value != null) {
                return Collections.enumeration(List.of(value));
            }
            return super.getHeaders(name);
        }
    }
}
