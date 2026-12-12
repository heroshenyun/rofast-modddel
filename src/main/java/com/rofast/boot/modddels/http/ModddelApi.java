package com.rofast.boot.modddels.http;

import com.fasterxml.jackson.annotation.JsonIgnore;
import com.rofast.boot.common.exceptions.ConfigException;
import com.rofast.boot.common.result.ModddelErrorDTO;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import com.rofast.boot.common.anno.Authorize;
import com.rofast.boot.common.anno.Comment;
import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.common.anno.field.IntegerField;
import com.rofast.boot.common.anno.field.ListField;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.common.result.ModddelError;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.http.interfaze.IReadOnlyApi;
import com.rofast.boot.modddels.http.interfaze.ServiceApi;
import com.rofast.boot.modddels.http.support.ApiBuilder;
import com.rofast.boot.modddels.http.support.ApiType;
import com.rofast.boot.modddels.http.support.ParamType;
import com.rofast.boot.modddels.http.support.RequestMethod;
import com.rofast.boot.modddels.http.support.AuthOption;
import com.rofast.boot.tools.Tools;
import lombok.*;
import lombok.extern.log4j.Log4j2;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;


@Builder(toBuilder = true)
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@NoArgsConstructor
@Data
@Authorize
@ValueObject(name = "模型API接口", code = "modddel-api")
@Log4j2
public class ModddelApi extends ValueObjectModddel<ModddelApi> implements IReadOnlyApi {

    private static final Map<String, ModddelApi> apiMap = new LinkedHashMap<>();
    private static int apiCounter = 0;

    @StringField(name = "api路径", notEmpty = true)
    private String path;

    @StringField(name = "api名称", notEmpty = true)
    private String name;

    @StringField(name = "api类型", selection = ApiType.class)
    private String type;

    @StringField(name = "权限需求", selection = AuthOption.class)
    private String checkType;

    @StringField(name = "允许角色")
    private String allowUsers;

    @StringField(name = "method类型", selection = RequestMethod.class)
    private String httpMethod;

    @IntegerField(name = "每分钟限制次数")
    private Integer limitPerMinute;

    @StringField(name = "入参类型", selection = ParamType.class)
    private String paramType;

    @Comment("""
            如果写成[{"field":"字段", "type":"类型", "name":"名称", "memo":"备注"}]的形式，将会被渲染成表格
            """)
    @ListField(name = "入参描述列表")
    private List<ModddelParam> paramDesc;

    @StringField(name = "入参例示")
    private String paramExample;

    @StringField(name = "入参模型编码")
    private String paramCode;

    @StringField(name = "返回值类型", selection = ParamType.class)
    private String respType;

    @StringField(name = "返回值模型编码")
    private String respCode;

    @Comment("""
            如果写成[{"field":"字段", "type":"类型", "name":"名称","memo":"备注"}]的形式，将会被渲染成表格
            """)
    @ListField(name = "返回值描述列表")
    private List<ModddelParam> respDesc;

    @StringField(name = "返回值例示")
    private String respExample;

    @StringField(name = "接口描述")
    private String comment;

    @JsonIgnore
    @Comment("API映射方法")
    private transient Method method;

    @JsonIgnore
    public Method getMethod() {
        return method;
    }

    public static void parseApi(Class clazz) {
        var apis = ApiBuilder.build(clazz);
        for (var api : apis) {
            String key = api.getHttpMethod() + ":" + api.getPath();
            apiMap.put(key, api);
            apiCounter++;
            log.info("第{}个接口, {}, {} {}", apiCounter, api.getName(), api.getHttpMethod(), api.getPath());
        }
    }

    public static void parseApiFromDefine(IReadOnlyDefine define) {
        var apis = ApiBuilder.buildFromDefine(define);
        for (var api : apis) {
            String key = api.getHttpMethod() + ":" + api.getPath();
            apiMap.put(key, api);
            apiCounter++;
            log.info("第{}个接口, {}, {} {}", apiCounter, api.getName(), api.getHttpMethod(), api.getPath());
        }
    }

    public static int removeByModelCode(String modelCode) {
        String prefix = "/modddels/" + modelCode;
        String wsPrefix = "/modddel-ws/" + modelCode;
        var keysToRemove = apiMap.keySet().stream()
                .filter(k -> {
                    var parts = k.split(":", 2);
                    return parts.length == 2 && (parts[1].startsWith(prefix) || parts[1].startsWith(wsPrefix));
                })
                .toList();
        for (var key : keysToRemove) {
            apiMap.remove(key);
        }
        apiCounter -= keysToRemove.size();
        return keysToRemove.size();
    }

    public static int getApiCount() {
        return apiCounter;
    }

    public  IReadOnlyApi gainApi(String key) {
        return apiMap.get(key);
    }

    public  IReadOnlyApi gainApi(String httpMethod, String path) {
        var api = apiMap.get(httpMethod + ":" + path);
        if (api == null) {
            throw new ConfigException("接口不存在:" + httpMethod + " " + path);
        }
        return api;
    }

    public List<IReadOnlyApi> loadServiceApi(String whatMethod, String whatPath, String query) {
        var serviceApi = this.envImplOrNull(ServiceApi.class);
        if (serviceApi == null) return List.of();
        var overrides = serviceApi.serviceApi();
        if (overrides == null) return List.of();
        List<IReadOnlyApi> result = new ArrayList<>();
        for (var i : overrides) {
            if (!Tools.isEmpty(whatPath) && !whatPath.equals(i.getPath())) {
                continue;
            }
            if (!Tools.isEmpty(whatMethod) && !whatMethod.equals(i.getHttpMethod())) {
                continue;
            }
            if (!Tools.isEmpty(query)) {
                var name = i.getName();
                var path = i.getPath();
                boolean match = (!Tools.isEmpty(name) && name.contains(query))
                        || (!Tools.isEmpty(path) && path.contains(query));
                if (!match) {
                    continue;
                }
            }
            var api = apiMap.get(i.getHttpMethod() + ":" + i.getPath());
            if (api == null) {
                if (Tools.eq(i.getType(), ApiType.SELF_DEFINED)) {
                    result.add(i);
                } else {
                    throw new ConfigException("ServiceApi中配置的接口不存在:" + i.getHttpMethod() + ":" + i.getPath());
                }
            } else {
                result.add(api.copyWithOverride(i));
            }
        }
        return result;
    }

    private IReadOnlyApi copyWithOverride(IReadOnlyApi override) {
        var copy = new ModddelApi();
        copy.setPath(this.path);
        copy.setName(!Tools.isEmpty(override.getName()) ? override.getName() : this.name);
        copy.setType(this.type);
        copy.setCheckType(this.checkType);
        copy.setAllowUsers(this.allowUsers);
        copy.setHttpMethod(this.httpMethod);
        copy.setLimitPerMinute(this.limitPerMinute);
        copy.setParamType(this.paramType);
        copy.setParamDesc(!Tools.isEmpty(override.getParamDesc()) ? override.getParamDesc() : this.paramDesc);
        copy.setParamExample(!Tools.isEmpty(override.getParamExample()) ? override.getParamExample() : this.paramExample);
        copy.setParamCode(this.paramCode);
        copy.setRespType(this.respType);
        copy.setRespCode(this.respCode);
        copy.setRespDesc(!Tools.isEmpty(override.getRespDesc()) ? override.getRespDesc() : this.respDesc);
        copy.setRespExample(!Tools.isEmpty(override.getRespExample()) ? override.getRespExample() : this.respExample);
        copy.setComment(!Tools.isEmpty(override.getComment()) ? override.getComment() : this.comment);
        copy.setMethod(this.method);
        return copy;
    }

    public List<IReadOnlyApi> loadModddelApi(String modelCode, String whatMethod, String whatPath) {
        String prefix = "/modddels/" + modelCode;
        List<IReadOnlyApi> result = new ArrayList<>();
        for (var api : apiMap.values()) {
            if (!api.getPath().startsWith(prefix)) {
                continue;
            }
            if (!Tools.isEmpty(whatPath) && !whatPath.equals(api.getPath())) {
                continue;
            }
            if (!Tools.isEmpty(whatMethod) && !whatMethod.equals(api.getHttpMethod())) {
                continue;
            }
            result.add((IReadOnlyApi)   api);
        }
        return result;
    }

    public List<ModddelErrorDTO> loadServiceError() {
        var serviceApi = this.envImplOrNull(ServiceApi.class);
        if (serviceApi != null) {
            var errors = serviceApi.serviceErrors();
            if (errors != null) {
                return errors;
            }
        }
        return java.util.Arrays.stream(ModddelError.values())
                .map(ModddelErrorDTO::from)
                .toList();
    }

    @Override
    public void runAfterRegister() {
        super.runAfterRegister();
        var serviceApi = this.envImplOrNull(ServiceApi.class);
        if (serviceApi == null) return;
        var overrides = serviceApi.serviceApi();
        if (overrides == null) return;
        for (var api : overrides) {
            String key = api.getHttpMethod() + ":" + api.getPath();
            if (!apiMap.containsKey(key) && !Tools.eq(api.getType(), ApiType.SELF_DEFINED)) {
                throw new ConfigException("ServiceApi中配置的接口不存在:" + key);
            }
        }
    }

}



