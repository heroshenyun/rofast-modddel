package com.rofast.boot.controller;

import com.rofast.boot.common.result.ModddelError;
import com.rofast.boot.common.result.Result;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.env.support.IModddelEnvironment;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.common.exceptions.OperationDisallowedException;
import com.rofast.boot.i18n.I18nEnv;
import com.rofast.boot.modddels.http.ModddelApi;
import com.rofast.boot.modddels.http.ModddelAuth;
import com.rofast.boot.modddels.http.support.ApiMdBuilder;
import com.rofast.boot.modddels.http.support.AuthOption;
import com.rofast.boot.repository.DbRepository;
import com.rofast.boot.tools.*;
import com.rofast.boot.tools.*;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;

import java.util.*;

@Log4j2
@RestController
@RequestMapping("${modddels.service:}/modddels")
@SuppressWarnings({"rawtypes", "unchecked", "unused"})
public class ModddelStructureController {

    @Autowired
    private IModddelEnvironment env;
    @Autowired
    private HttpServletRequest request;

    /**
     * 生产环境检查：当 modddels.prod 配置为 true 时，
     * ddl、all-service-api、{modelCode}/api、all-service-error 等结构性/诊断性接口一律封禁。
     * 未配置或配置为 false 时视为非生产环境，正常开放（仍走各自的鉴权）。
     */
    private void checkProd() {
        if (Tools.toBoolean(SpringUtils.getProperty("modddels.prod"), false)) {
            throw new OperationDisallowedException("生产环境不开放此接口");
        }
    }

    @GetMapping("/{modelCode}/modddel")
    public Result<Object> modddel(@PathVariable("modelCode") String modelCode) {
        var api = env.env(ModddelApi.class).gainApi("GET", "/modddels/" + modelCode + "/modddel");
        env.env(ModddelAuth.class).authHandler(api, request, request.getQueryString());
        var res = ModddelEnvironment.gainModel(modelCode);
        if (res == null) {
            throw new ParamDisallowedException("您请求的模型未注册:" + modelCode);
        }
        var modddelObject = InjectTools.copyAndTranslate(res);
        return Result.okWithObj(modddelObject);
    }

    @GetMapping("/i18n/yaml")
    public Result<Object> i18nYaml(@RequestParam("language") String language) {
        checkProd();
        env.env(ModddelAuth.class).authHandler(AuthOption.LOGIN, new String[]{"jwt"}, request, request.getQueryString());
        return Result.okWithObj(I18nEnv.generateContent(language));
    }

    @GetMapping("/{modelCode}/ddl")
    public Result<Object> ddl(@PathVariable("modelCode") String modelCode) {
        checkProd();
        env.env(ModddelAuth.class).authHandler(AuthOption.INNER, new String[]{"jwt"}, request, request.getQueryString());
        var res = ModddelEnvironment.gainModel(modelCode);
        if (res == null) {
            throw new ParamDisallowedException("您请求的模型不存在:" + modelCode);
        }
        String s = SpringUtils.getBean(DbRepository.class).generateDDL(res);
        return Result.okWithObj(s);
    }

    @PostMapping("/generate-sign")
    public Result<Map<String,Object>> sign(@RequestBody Map<String,Object> param) {
        checkProd();
        env.env(ModddelAuth.class).authHandler(AuthOption.LOGIN, new String[]{"jwt"}, request, request.getQueryString());
        var content = Tools.toString(param.get("content"));
        var partnerCode = Tools.toString(param.get("partnerCode"));
        var secret = TokenUtils.getSignSecret(partnerCode, null, null);
        if(secret == null) {
            return Result.error(ModddelError.NOT_FOUND.code(), "找不到对接方");
        }
        var timestamp = System.currentTimeMillis();
        var tntId = ThreadLocalTools.getTntId();
        String originStr;
        if (!Tools.isEmpty(tntId)) {
            originStr = partnerCode + "#" + tntId + "#" + timestamp + "#" + content;
        } else {
            originStr = partnerCode + "#" + timestamp + "#" + content;
        }
        var sign = SignAuthTools.genToken(originStr, secret);
        return Result.okWithObj(Map.of("加密原文本", originStr, "请求头",
                Map.of("Partner-Code", partnerCode,
                        "Access-Sign", sign,
                        "Timestamp", timestamp,
                        "User-Lang", "zh")));
    }


    @GetMapping("/all-service-api")
    public Result serviceApi(@RequestParam(value = "method", required = false) String whatMethod,
                             @RequestParam(value = "path", required = false) String whatPath,
                             @RequestParam(value = "query", required = false) String query,
                             @RequestParam(value = "display", required = false) String display) {
        checkProd();
        env.env(ModddelAuth.class).authHandler(AuthOption.INNER, new String[]{"jwt"}, request, request.getQueryString());
        var apis = env.env(ModddelApi.class).loadServiceApi(whatMethod, whatPath, query);
        if("markdown".equals(display)) {
            return Result.okWithObj(ApiMdBuilder.toMarkdown(apis));
        } else {
            return Result.okWithList(apis);
        }
    }

    @GetMapping("/all-service-error")
    public Result allServiceError() {
        checkProd();
        env.env(ModddelAuth.class).authHandler(AuthOption.INNER, new String[]{"jwt"}, request, request.getQueryString());
        var errors = env.env(ModddelApi.class).loadServiceError();
        return Result.okWithList(errors);
    }

    @GetMapping("/{modelCode}/api")
    public Result api(@PathVariable("modelCode") String modelCode,
                                    @RequestParam(value = "method", required = false) String whatMethod,
                      @RequestParam(value = "path", required = false) String whatPath,
                      @RequestParam(value = "display", required = false) String display) {
        checkProd();
        env.env(ModddelAuth.class).authHandler(AuthOption.LOGIN, new String[]{"jwt"}, request, request.getQueryString());
        var define = ModddelEnvironment.gainModel(modelCode);
        if (define == null) {
            return Result.error(ModddelError.FORBIDDEN.code(), "您请求的模型未注册:" + modelCode);
        }
        var apis = env.env(ModddelApi.class).loadModddelApi(modelCode, whatMethod, whatPath);
        if("markdown".equals(display)) {
            return Result.okWithObj(ApiMdBuilder.toMarkdown(apis));
        } else {
            return Result.okWithList(apis);
        }
    }
}
