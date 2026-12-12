package com.rofast.boot.controller.support;

import lombok.extern.log4j.Log4j2;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.InterceptorRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * This class configures the MVC (Model-View-Controller) components of the application,
 * including interceptors and other settings.
 * It implements {@link WebMvcConfigurer} to customize the behavior of Spring MVC within the application context.
 */
@Configuration
@Log4j2
public class ModddelMvcConfig implements WebMvcConfigurer {
    /**
     * This method adds interceptors to the Spring MVC framework.
     * It registers an instance of {@link RequestInterceptor} to intercept requests.
     * @param registry The registry to which interceptors are added.
     */
    @Override
    public void addInterceptors(InterceptorRegistry registry) {
        log.info("注册拦截器");
        registry.addInterceptor(new RequestInterceptor())
                .addPathPatterns("/**") //拦截所有请求，包括静态资源文件
                .excludePathPatterns("/", "/login", "/index.html", "/user/login", "/css/**", "/images/**", "/js/**", "/fonts/**"); //放行登录页，登陆操作，静态资源
    }

}