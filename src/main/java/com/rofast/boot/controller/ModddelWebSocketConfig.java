package com.rofast.boot.controller;

import com.rofast.boot.controller.support.ModddelWebSocketHandler;
import com.rofast.boot.env.support.IModddelEnvironment;
import com.rofast.boot.controller.support.WsAuthInterceptor;
import com.rofast.boot.tools.SpringUtils;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.web.socket.server.standard.ServletServerContainerFactoryBean;
import org.springframework.context.annotation.Bean;

@Configuration
@EnableWebSocket
@Log4j2
@ConditionalOnProperty(name = "modddels.ws.enabled", havingValue = "true")
public class ModddelWebSocketConfig implements WebSocketConfigurer {

    @Autowired
    private IModddelEnvironment env;

    @Bean
    public ServletServerContainerFactoryBean createWebSocketContainer() {
        ServletServerContainerFactoryBean container = new ServletServerContainerFactoryBean();
        container.setMaxTextMessageBufferSize(512 * 1024);
        container.setMaxBinaryMessageBufferSize(512 * 1024);
        container.setMaxSessionIdleTimeout(600000L);
        return container;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        String service = SpringUtils.getProperty("modddels.service");
        String path = "/" + service + (service.isEmpty() ? "" : "/") + "modddel-ws";
        log.info(">>>>>>>>>>>>>>>>>>>>>modddel ws WebSocket已启用，端点: {}>>>>>>>>>>>>>>", path);
        registry.addHandler(new ModddelWebSocketHandler(env), path)
                .addInterceptors(new WsAuthInterceptor(env))
                .setAllowedOrigins("*");
    }
}
