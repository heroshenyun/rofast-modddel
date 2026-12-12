package com.rofast.boot.controller.support;

import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.modddels.http.ModddelAuth;
import com.rofast.boot.tools.ThreadLocalTools;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.log4j.Log4j2;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.servlet.ModelAndView;

/**
 * This class is a Spring MVC interceptor that initializes and clears the authentication context for each request.
 * It is used to ensure that each request has its own authentication context and does not interfere with other requests.
 */
@Log4j2
public class RequestInterceptor implements HandlerInterceptor {

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler)
            throws Exception {
        if (!ModddelEnvironment.hasReady()) {
            log.warn("系统尚未就绪，拒绝请求: {} {}", request.getMethod(), request.getRequestURI());
            response.setStatus(HttpServletResponse.SC_SERVICE_UNAVAILABLE);
            response.setContentType("application/json;charset=UTF-8");
            response.getWriter().write("{\"error\":\"系统正在启动中，请稍后再试\"}");
            return false;
        }
        ModddelAuth.initThreadLocal(request);
        return HandlerInterceptor.super.preHandle(request, response, handler);
    }

    /**
     * Clears the authentication context for each request by calling {@link ThreadLocalTools#clear()} method
     * after the request is processed before rendering the view.
     *
     * @param request      The HTTP servlet request.
     * @param response     The HTTP servlet response.
     * @param handler      The handler object that this interceptor is associated with.
     * @param modelAndView The ModelAndView that the handler returned (can be null).
     * @throws Exception If there is an error during the post-handle phase.
     */
    @Override
    public void postHandle(HttpServletRequest request, HttpServletResponse response, Object handler,
                           ModelAndView modelAndView) throws Exception {
        ThreadLocalTools.clear();
        HandlerInterceptor.super.postHandle(request, response, handler, modelAndView);
    }

    /**
     * Clears the authentication context for each request by calling {@link ThreadLocalTools#clear()} method
     * after the request is completed and the view is rendered.
     *
     * @param request  The HTTP servlet request.
     * @param response The HTTP servlet response.
     * @param handler  The handler object that this interceptor is associated with.
     * @param ex       The exception thrown on handler execution, if any.
     * @throws Exception If there is an error during the after-completion phase.
     */
    @Override
    public void afterCompletion(HttpServletRequest request, HttpServletResponse response, Object handler, Exception ex)
            throws Exception {
        ThreadLocalTools.clear();
        HandlerInterceptor.super.afterCompletion(request, response, handler, ex);
    }
}
