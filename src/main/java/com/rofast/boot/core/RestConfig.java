package com.rofast.boot.core;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.cloud.client.loadbalancer.LoadBalanced;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.client.RestTemplate;

/**
 * 用于配置负载均衡 {@link RestTemplate} 的配置类。
 * 仅在启用微服务模式（modddels.cloud.enabled=true）时生效。
 */
@Configuration
@ConditionalOnProperty(name = "modddels.cloud.enabled", havingValue = "true")
public class RestConfig {

    /**
     * 定义一个负载均衡的 {@link RestTemplate} Bean。
     *
     * @return 新的 {@link RestTemplate} 实例。
     */
    @Bean
    @LoadBalanced
    public RestTemplate restTemplate() {
        return new RestTemplate();
    }
}
