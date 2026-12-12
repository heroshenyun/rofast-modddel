package com.rofast.boot.tools;

import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.slf4j.Slf4j;

import java.util.List;

@Slf4j
public class NetTools {

    /**
     * Obtain the source IP of the HTTP request message.
     *
     * @param request HTTP request message object.
     * @return The source IP of the HTTP request message.
     */
    public static String getIpAddr(HttpServletRequest request) {
        if (request == null) {
            return "unknown";
        }
        //尝试从特定的头传值解析
        String ip = null;
        for(String key : List.of("X-Real-IP","X-Forwarded-For", "Proxy-Client-IP", "WL-Proxy-Client-IP")) {
            ip = parseIp(request, key);
            if(ip != null) {
                break;
            }
        }
        //从servlet解析
        if(ip == null) {
            ip = request.getRemoteAddr();
        }
        return "0:0:0:0:0:0:0:1".equals(ip) ? "127.0.0.1" : ip;
    }

    /**
     *
     * @param request request对象
     * @param key http header key
     * @return 如果解析到，就返回String，否则返回null
     */
    private static String parseIp(HttpServletRequest request, String key) {
        var content = request.getHeader(key);
        if(content == null || content.trim().isEmpty() || "unknown".equals(content)) {
            return null;
        }
        return content.split(",")[0].trim();
    }

}
