package com.rofast.boot.core.valueobject;

import com.rofast.boot.core.valueobject.support.ClientType;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.tools.ThreadLocalTools;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.RestTemplate;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

/**
 * 微服务系统中跨服务连接模型的基类。
 *
 * @param <T> 继承 MicroSvcModddel 的模型类类型，需满足自引用约束（如 class Xxx extends MicroSvcModddel&lt;Xxx&gt;）。
 */
public abstract class MicroSvcModddel<T extends MicroSvcModddel<T>> extends RemoteModddel<T> {

    /**
     * 生成跨服务连接的请求头信息。
     *
     * @return 包含跨服务连接所需请求头信息的 HttpHeaders 对象。
     */
    @Override
    protected HttpHeaders gainHeader(String api, Object paramStr) {
        HttpHeaders headers = new HttpHeaders();
        //防止中文乱码
        ThreadLocalTools.getMap().forEach((k,v) -> headers.set(k, URLEncoder.encode(v, StandardCharsets.UTF_8)));
        headers.set(ThreadLocalTools.MODDDEL_CLIENT_TYPE, URLEncoder.encode(ClientType.MicroSvc.name(), StandardCharsets.UTF_8));
        return headers;
    }

    /**
     * 从 Spring 上下文中获取 RestTemplate Bean。
     *
     * @return 从 Spring 上下文中获取的 RestTemplate 对象。
     */
    @Override
    protected RestTemplate gainRestTemplate() {
        return SpringUtils.getBean(RestTemplate.class);
    }
}
