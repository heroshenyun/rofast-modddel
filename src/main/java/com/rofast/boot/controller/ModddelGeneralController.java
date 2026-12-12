package com.rofast.boot.controller;

import com.alibaba.fastjson.JSON;
import com.rofast.boot.common.result.Result;
import com.rofast.boot.env.support.IModddelEnvironment;
import com.rofast.boot.modddels.http.ModddelApi;
import com.rofast.boot.modddels.http.ModddelAuth;
import com.rofast.boot.modddels.http.interfaze.IReadOnlyApi;
import com.rofast.boot.modddels.http.support.RequestMethod;
import com.rofast.boot.modddels.data.ModddelApiAccessRule;
import com.rofast.boot.tools.Convertor;
import com.rofast.boot.tools.ThreadLocalTools;
import com.rofast.boot.tools.Tools;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import java.lang.reflect.InvocationTargetException;
import java.util.Map;

@Log4j2
@RestController
@RequestMapping("${modddels.service:}/modddels")
public class ModddelGeneralController {

    @Autowired
    private IModddelEnvironment env;
    @Autowired
    private HttpServletRequest request;

    @PostMapping("/{modelCode}/{methodCode}")
    public Object generalPostMethod(@PathVariable("modelCode") String modelCode,
                                    @PathVariable("methodCode") String methodCode,
                                    @RequestBody String paramStr) throws InvocationTargetException, IllegalAccessException {
        return postOrPut(modelCode, methodCode, paramStr, RequestMethod.POST);
    }

    private Object postOrPut(String modelCode, String methodCode, String paramStr, RequestMethod postOrPut) throws InvocationTargetException, IllegalAccessException {
        var api = this.auth(modelCode, methodCode, postOrPut, paramStr);
        var environment = env.env(modelCode);
        if (api.getMethod().getParameterCount() == 0) {
            return api.getMethod().invoke(environment);
        }
        var param = Convertor.parsePostParam(api.getParamType(), api.getParamCode(), paramStr);
        return api.getMethod().invoke(environment, param);
    }

    private IReadOnlyApi auth(String modelCode, String methodCode, RequestMethod postOrPut, String paramStr) {
        env.env(ModddelApiAccessRule.class).checkAccess(modelCode, postOrPut, Tools.camelToKebab(methodCode));
        String path = "/modddels/" + modelCode + "/" + Tools.camelToKebab(methodCode);
        var api = env.env(ModddelApi.class).gainApi(postOrPut.name(), path);
        env.env(ModddelAuth.class).authHandler(api, request, paramStr);
        return api;
    }

    @PutMapping("/{modelCode}/{methodCode}")
    public Object generalPutMethod(@PathVariable("modelCode") String modelCode,
                                   @PathVariable("methodCode") String methodCode,
                                   @RequestBody String paramStr) throws InvocationTargetException, IllegalAccessException {
        return postOrPut(modelCode,methodCode,paramStr, RequestMethod.PUT);
    }

    @GetMapping("/{modelCode}/{methodCode}")
    public Object generalGetMethod(@PathVariable("modelCode") String modelCode,
                                   @PathVariable("methodCode") String methodCode,
                                   @RequestParam Map<String, Object> paramMap)
            throws InvocationTargetException, IllegalAccessException {
        return getOrDelete(modelCode, methodCode, paramMap, RequestMethod.GET);
    }

    private Object getOrDelete(String modelCode, String methodCode, Map<String, Object> paramMap, RequestMethod getOrDelete) throws InvocationTargetException, IllegalAccessException {
        var api = this.auth(modelCode, methodCode, getOrDelete, request.getQueryString());
        var environment = env.env(modelCode);
        if (api.getMethod().getParameterCount() == 0) {
            return api.getMethod().invoke(environment);
        }
        var param = Convertor.parseGetParam(api.getParamType(), api.getParamCode(), paramMap);
        var res =  api.getMethod().invoke(environment, param);
        return res;
    }



    @DeleteMapping("/{modelCode}/{methodCode}")
    public Object generalDeleteMethod(@PathVariable("modelCode") String modelCode,
                                      @PathVariable("methodCode") String methodCode,
                                      @RequestParam Map<String, Object> paramMap)
            throws InvocationTargetException, IllegalAccessException {
        return getOrDelete(modelCode, methodCode, paramMap, RequestMethod.DELETE);
    }

    @PostMapping(value = "/{modelCode}/stream/{methodCode}",
                 produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public Flux<ServerSentEvent<String>> sseMethod(
            @PathVariable("modelCode") String modelCode,
            @PathVariable("methodCode") String methodCode,
            @RequestBody String paramStr) {

        String path = "/modddels/" + modelCode + "/stream/" + Tools.camelToKebab(methodCode);
        var api = env.env(ModddelApi.class).gainApi("SSE", path);
        env.env(ModddelAuth.class).authHandler(api, request, paramStr);

        Map<String, String> ctx = ThreadLocalTools.snapshot();

        var environment = env.env(modelCode);

        Flux<?> eventFlux;
        try {
            if (api.getMethod().getParameterCount() == 0) {
                eventFlux = (Flux<?>) api.getMethod().invoke(environment);
            } else {
                var param = Convertor.parsePostParam(api.getParamType(), api.getParamCode(), paramStr);
                eventFlux = (Flux<?>) api.getMethod().invoke(environment, param);
            }
        } catch (Exception e) {
            log.error("SSE方法调用失败: {}", e.getMessage(), e);
            Result<?> error = Result.serverError(e.getCause() != null ? e.getCause().getMessage() : e.getMessage());
            return Flux.just(ServerSentEvent.<String>builder()
                    .data(JSON.toJSONString(error)).build());
        }

        return eventFlux
                .doOnSubscribe(sub -> ThreadLocalTools.restore(ctx))
                .doFinally(signal -> ThreadLocalTools.clearSnapshot())
                .map(event -> ServerSentEvent.<String>builder()
                        .data(JSON.toJSONString(event))
                        .build());
    }
}
