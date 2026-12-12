package com.rofast.boot.modddels.http.support;

import com.alibaba.fastjson.JSONObject;
import com.rofast.boot.common.anno.*;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import com.rofast.boot.common.result.ModddelError;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyField;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.modddels.env.support.IdSource;
import com.rofast.boot.modddels.env.support.SelectionItem;
import com.rofast.boot.modddels.http.ModddelApi;
import com.rofast.boot.modddels.http.ModddelParam;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.tools.Convertor;
import com.rofast.boot.tools.Tools;
import lombok.extern.log4j.Log4j2;

import java.util.*;
import java.util.stream.Collectors;

@SuppressWarnings({"rawtypes", "unchecked"})
@Log4j2
class InnerApiBuilder {

    private static ModddelApi baseApiBuilder(Authorize auth, AllowUser allowUser,
                                             String path, String name,
                                             AuthOption authOption,
                                             String[] allowUserArr,
                                             RequestMethod httpMethod) {
        // 返回已构建的基座对象，调用方通过 toBuilder() 续接定制；
        // 签名不引用 Lombok 生成的 builder 类，javadoc 才能从源码完整解析
        return ModddelApi.builder().path(path).name(name)
                .type(ApiType.INNER.name()).checkType(authOption.name())
                .allowUsers(allowUser == null ? "jwt" : String.join(",", allowUserArr))
                .httpMethod(httpMethod.name())
                .limitPerMinute(-1)
                .build();
    }

    static void build(Class clazz, IReadOnlyDefine define, String modelCode, List<ModddelApi> apiList) {
        var auth = clazz == null ? null : (Authorize) clazz.getAnnotation(Authorize.class);
        if (auth == null) {
            return;
        }
        var allowUser = (AllowUser) clazz.getAnnotation(AllowUser.class);
        var innerApiDoc = (InnerApiDoc) clazz.getAnnotation(InnerApiDoc.class);
        var logicDelete = (LogicDelete) clazz.getAnnotation(LogicDelete.class);
        var preUrl = "/modddels/";

        var idFrom = IdSource.SNOWFLAKE.getSelections().stream().
                filter(i -> Tools.eq(define.getIdFrom(), i.getValue())).findFirst().orElse(new SelectionItem(null, "没有定义ID"));

        String sampleDataJson = buildSampleDataJson(define);
        String sampleListResult = wrapResultListJson(List.of(JSONObject.parseObject(sampleDataJson)));
        String samplePageResult = wrapResultPageJson(List.of(JSONObject.parseObject(sampleDataJson)));

        var insertFields = new ArrayList<>(define.getDefaultFields());
        var insertIdMemo = Tools.eq(idFrom.getValue(), IdSource.EXTERNAL) ? "ID依赖外部传入，新增必传" : "ID内部依靠【" + idFrom.getName() + "】生成，必须保持空";
        var insertParamDesc = ApiBuilder.getFieldDesc(insertFields, define, null, modelCode + ":POST-新增", insertIdMemo);
        var insertExample = buildPostPutParamExample(insertParamDesc, Tools.eq(idFrom.getValue(), IdSource.EXTERNAL));
        apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode, "新增" + define.getModelName(), AuthOption.NONE, allowUser == null ? null : allowUser.insert(), RequestMethod.POST)
                .toBuilder().checkType(auth.insert().name())
                .paramType(ParamType.LIST_MODDDEL.name()).paramCode(modelCode)
                .paramDesc(insertParamDesc)
                .paramExample("[" + insertExample.toJSONString() + "]")
                .respType(ParamType.LIST_STRING.name()).respCode(null).respDesc(null)
                .respExample(wrapResultListJson(List.of("1800001001")))
                .comment(innerApiDoc != null ? innerApiDoc.insert() : "妥善保存，可以用于加载")
                .build());

        var updateParamDesc = ApiBuilder.getFieldDesc(define.getDefaultFields(), define, null, modelCode + ":PUT-更新", "ID必传，用于定位数据");
        var updateExample = buildPostPutParamExample(updateParamDesc, true);
        apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode, "更新" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.update(), RequestMethod.PUT)
                .toBuilder().checkType(auth.update().name())
                .paramType(ParamType.LIST_MODDDEL.name()).paramCode(modelCode)
                .paramDesc(updateParamDesc)
                .paramExample("[" + updateExample.toJSONString() + "]")
                .respType(ParamType.LIST_STRING.name()).respCode(null).respDesc(null)
                .respExample(wrapResultListJson(List.of("1800001001")))
                .comment(innerApiDoc != null ? innerApiDoc.update() : """
                        更新接口
                        1，更新接口必须传递ID，用于寻找需要更新的数据。
                        2，使用"传值即更新，不传不更新"的逻辑，所以只需要传递"ID字段 + 需要更新的字段" 即可
                        3，标记为【永不更新】的字段传值也不会更新
                        4，隐藏字段List<String> _setNull用于将字段值更新为空（如果已经传值且为【非空】则会无效）
                        5，有默认值的字段不会被更新为空
                        6，可以接受json对象/数组，即批量/单个更新都可以
                        """)
                .build());

        apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode, "删除" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.delete(), RequestMethod.DELETE)
                .toBuilder().checkType(auth.delete().name())
                .paramType(ParamType.MAP.name()).paramCode(null).paramDesc(List.of(
                        buildParam("ids", "string", "ID", "多个ID用英文,隔开", "1800001001,1800001002")))
                .paramExample("?ids=1800001001,1800001002")
                .respType(ParamType.NONE.name()).respCode(null).respDesc(null)
                .respExample(wrapResultJson(null))
                .comment(innerApiDoc != null ? innerApiDoc.delete() : "删除要谨慎！" + (logicDelete == null ? "" : "[逻辑删除：" + logicDelete.value() + "]"))
                .build());

        var ds = define.getDefaultFields().size();
        var cascadeFields = buildParam("fields", "string", "返回值字段",
                "返回哪些字段,默认字段见文档开头描述,默认：" + define.getDefaultFields() + "，可以写多层,顶层可选：" + define.getFieldMap().keySet() + "，具体见模型描述",
                String.join(",", ds > 3 ? define.getDefaultFields().subList(1, 3) : define.getDefaultFields()));

        apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode, "按照ID获取" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.gain(), RequestMethod.GET)
                .toBuilder().checkType(auth.gain().name())
                .paramType(ParamType.MAP.name()).paramCode(null).paramDesc(List.of(
                        buildParam("ids", "string", "ID", "多个ID用英文逗号【,】隔开", "1800001001"),
                        cascadeFields))
                .paramExample("?ids=1800001001")
                .respType(ParamType.LIST_MODDDEL.name()).respCode(modelCode)
                .respDesc(ApiBuilder.getFieldDesc(null, define, null, modelCode + ":GET-按ID获取", ""))
                .respExample(sampleListResult)
                .comment(innerApiDoc != null ? innerApiDoc.selectByIds() : "将会返回一个list")
                .build());

        ModddelParam f2 = (ModddelParam) Convertor.copy(cascadeFields);
        f2.setField("_fields");
        var listFs = ApiBuilder.getFieldDesc(define.getDefaultFields(), define, List.of(
                f2,
                buildParam("_from", "integer", "开始下标", "开始下标，默认0", "0"),
                buildParam("_size", "integer", "返回值长度", "返回结果长度，默认20", "20"),
                buildParam("_sort", "string", "返回值排序", "排序字段，默认id", "id"),
                buildParam("_desc", "string", "是否倒序", "是否倒序，默认true", "true")
        ), modelCode + ":GET-list", "输入ID约等于精确匹配");
        apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode + "/list", "按照字段查询" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.query(), RequestMethod.GET)
                .toBuilder().checkType(auth.query().name())
                .paramType(ParamType.MODDDEL.name()).paramCode(modelCode).paramDesc(listFs)
                .paramExample("?" + String.join("&", listFs.stream().map(f -> f.getField() + "=" + f.getExampleValue()).collect(Collectors.toList()).subList(0, 3)))
                .respType(ParamType.LIST_MODDDEL.name()).respCode(modelCode)
                .respDesc(ApiBuilder.getFieldDesc(null, define, null, modelCode + ":GET-list", "请妥善保存，增删改关键字段"))
                .respExample(sampleListResult)
                .comment(innerApiDoc != null ? innerApiDoc.list() : "将会返回一个list，所有非内置字段都是按照equal即==关系解析为过滤字段")
                .build());

        apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode + "/polish", "按照波兰表达式查询" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.query(), RequestMethod.GET)
                .toBuilder().checkType(auth.query().name())
                .paramType(ParamType.MODDDEL.name()).paramCode(modelCode).paramDesc(List.of(
                        cascadeFields,
                        buildParam("from", "integer", "开始下标", "开始下标，默认0", "0"),
                        buildParam("size", "integer", "返回值长度", "返回结果长度，默认20", "20"),
                        buildParam("sort", "string", "返回值排序", "排序字段，默认id", "id"),
                        buildParam("desc", "string", "是否倒序", "是否倒序，默认true", "true"),
                        buildParam("polish", "string", "波兰表达式", "可用字段详见模型字段，都可以用作过滤字段", "name eq 张三")))
                .paramExample("")
                .respType(ParamType.LIST_MODDDEL.name()).respCode(modelCode)
                .respDesc(ApiBuilder.getFieldDesc(null, define, null, modelCode + ":GET-polish", "请妥善保存，增删改关键字段"))
                .respExample(sampleListResult)
                .comment(innerApiDoc != null ? innerApiDoc.polish() : "fields或者查询条件可以多层级写")
                .build());

        apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode + "/page", "按照波兰表达式分页查询" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.query(), RequestMethod.GET)
                .toBuilder().checkType(auth.query().name())
                .paramType(ParamType.MODDDEL.name()).paramCode(modelCode).paramDesc(List.of(
                        cascadeFields,
                        buildParam("from", "string", "开始下标", "开始下标，默认0", "0"),
                        buildParam("pageSize", "integer", "每页大小", "默认20", "20"),
                        buildParam("pageNo", "integer", "页码", "默认1", "1"),
                        buildParam("desc", "string", "是否倒序", "是否倒序，默认true", "true"),
                        buildParam("polish", "string", "波兰表达式", "可用字段详见模型字段，都可以用作过滤字段", "name eq 张三")))
                .paramExample("?polish=(name eq '张三')&fields=id,name")
                .respType(ParamType.LIST_MODDDEL.name()).respCode(modelCode)
                .respDesc(ApiBuilder.getFieldDesc(null, define, null, modelCode + ":GET-page", "请妥善保存，增删改关键字段"))
                .respExample(samplePageResult)
                .comment(innerApiDoc != null ? innerApiDoc.page() : "fields或者查询条件可以多层级写")
                .build());

        buildStructureEndpoints(clazz, define, modelCode, apiList);

        var excelAnno = (ModddelExcel) clazz.getAnnotation(ModddelExcel.class);
        if (excelAnno == null) return;
        buildExcelApis(auth, allowUser, innerApiDoc, define, preUrl, modelCode, apiList);
    }

    static void buildForValueObject(Class clazz, IReadOnlyDefine define, String modelCode, List<ModddelApi> apiList) {
        var auth = clazz == null ? null : (Authorize) clazz.getAnnotation(Authorize.class);
        if (auth == null) {
            return;
        }
        var allowUser = (AllowUser) clazz.getAnnotation(AllowUser.class);
        var innerApiDoc = (InnerApiDoc) clazz.getAnnotation(InnerApiDoc.class);
        var preUrl = "/modddels/";


        var ds = define.getDefaultFields().size();
        var cascadeFields = buildParam("fields", "string", "返回值字段",
                "返回哪些字段,默认字段见文档开头描述,默认：" + define.getDefaultFields() + "，可以写多层,顶层可选：" + define.getFieldMap().keySet() + "，具体见模型描述",
                String.join(",", ds > 3 ? define.getDefaultFields().subList(1, 3) : define.getDefaultFields()));

        if (isOverridden(clazz, "httpInsert", List.class)) {
            var insertFields = new ArrayList<>(define.getDefaultFields());
            var insertParamDesc = ApiBuilder.getFieldDesc(insertFields, define, null, modelCode + ":POST-新增", "ID依赖外部传入或内部生成");
            var insertExample = buildPostPutParamExample(insertParamDesc, false);
            apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode, "新增" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.insert(), RequestMethod.POST)
                    .toBuilder().checkType(auth.insert().name())
                    .paramType(ParamType.LIST_MODDDEL.name()).paramCode(modelCode)
                    .paramDesc(insertParamDesc).paramExample("[" + insertExample.toJSONString() + "]")
                    .respType(ParamType.LIST_STRING.name()).respExample(wrapResultListJson(List.of("1800001001")))
                    .comment(innerApiDoc != null ? innerApiDoc.insert() : "值对象新增接口")
                    .build());
        }

        if (isOverridden(clazz, "httpUpdate", List.class)) {
            var updateParamDesc = ApiBuilder.getFieldDesc(define.getDefaultFields(), define, null, modelCode + ":PUT-更新", "ID必传，用于定位数据");
            var updateExample = buildPostPutParamExample(updateParamDesc, true);
            apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode, "更新" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.update(), RequestMethod.PUT)
                    .toBuilder().checkType(auth.update().name())
                    .paramType(ParamType.LIST_MODDDEL.name()).paramCode(modelCode)
                    .paramDesc(updateParamDesc).paramExample("[" + updateExample.toJSONString() + "]")
                    .respType(ParamType.LIST_STRING.name()).respExample(wrapResultListJson(List.of("1800001001")))
                    .comment(innerApiDoc != null ? innerApiDoc.update() : "值对象更新接口")
                    .build());
        }

        if (isOverridden(clazz, "httpDelete", List.class)) {
            apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode, "删除" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.delete(), RequestMethod.DELETE)
                    .toBuilder().checkType(auth.delete().name())
                    .paramType(ParamType.MAP.name()).paramDesc(List.of(
                            buildParam("ids", "string", "ID", "多个ID用英文,隔开", "1800001001,1800001002")))
                    .paramExample("?ids=1800001001,1800001002")
                    .respType(ParamType.NONE.name()).respExample(wrapResultJson(null))
                    .comment(innerApiDoc != null ? innerApiDoc.delete() : "值对象删除接口")
                    .build());
        }

        if (isOverridden(clazz, "httpSelectByIds", List.class, String.class)) {
            apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode, "按照ID获取" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.gain(), RequestMethod.GET)
                    .toBuilder().checkType(auth.gain().name())
                    .paramType(ParamType.MAP.name()).paramDesc(List.of(
                            buildParam("ids", "string", "ID", "多个ID用英文逗号【,】隔开", "1800001001"), cascadeFields))
                    .paramExample("?ids=1800001001")
                    .respType(ParamType.LIST_MODDDEL.name()).respCode(modelCode)
                    .respDesc(ApiBuilder.getFieldDesc(null, define, null, modelCode + ":GET-按ID获取", ""))
                    .respExample(wrapResultListJson(List.of(JSONObject.parseObject(buildSampleDataJson(define)))))
                    .comment(innerApiDoc != null ? innerApiDoc.selectByIds() : "将会返回一个list")
                    .build());
        }

        if (isOverridden(clazz, "httpSelectList", Modddel.class, PolishConfig.class)) {
            ModddelParam f2 = (ModddelParam) Convertor.copy(cascadeFields);
            f2.setField("_fields");
            var listFs = ApiBuilder.getFieldDesc(define.getDefaultFields(), define, List.of(
                    f2,
                    buildParam("_from", "integer", "开始下标", "开始下标，默认0", "0"),
                    buildParam("_size", "integer", "返回值长度", "返回结果长度，默认20", "20"),
                    buildParam("_sort", "string", "返回值排序", "排序字段，默认id", "id"),
                    buildParam("_desc", "string", "是否倒序", "是否倒序，默认true", "true")
            ), modelCode + ":GET-list", "输入ID约等于精确匹配");
            apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode + "/list", "按照字段查询" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.query(), RequestMethod.GET)
                    .toBuilder().checkType(auth.query().name())
                    .paramType(ParamType.MODDDEL.name()).paramCode(modelCode).paramDesc(listFs)
                    .paramExample("?" + String.join("&", listFs.stream().map(f -> f.getField() + "=" + f.getExampleValue()).collect(Collectors.toList()).subList(0, 3)))
                    .respType(ParamType.LIST_MODDDEL.name()).respCode(modelCode)
                    .respDesc(ApiBuilder.getFieldDesc(null, define, null, modelCode + ":GET-list", ""))
                    .respExample(wrapResultListJson(List.of(JSONObject.parseObject(buildSampleDataJson(define)))))
                    .comment(innerApiDoc != null ? innerApiDoc.list() : "将会返回一个list，所有非内置字段都是按照equal即==关系解析为过滤字段")
                    .build());
        }

        if (isOverridden(clazz, "httpSelect", PolishNotation.class, PolishConfig.class)) {
            String sampleDataJson = buildSampleDataJson(define);
            String sampleListResult = wrapResultListJson(List.of(JSONObject.parseObject(sampleDataJson)));
            apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode + "/polish", "按照波兰表达式查询" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.query(), RequestMethod.GET)
                    .toBuilder().checkType(auth.query().name())
                    .paramType(ParamType.MODDDEL.name()).paramCode(modelCode).paramDesc(List.of(
                            cascadeFields,
                            buildParam("from", "integer", "开始下标", "开始下标，默认0", "0"),
                            buildParam("size", "integer", "返回值长度", "返回结果长度，默认20", "20"),
                            buildParam("sort", "string", "返回值排序", "排序字段，默认id", "id"),
                            buildParam("desc", "string", "是否倒序", "是否倒序，默认true", "true"),
                            buildParam("polish", "string", "波兰表达式", "可用字段详见模型字段，都可以用作过滤字段", "name eq 张三")))
                    .respType(ParamType.LIST_MODDDEL.name()).respCode(modelCode)
                    .respDesc(ApiBuilder.getFieldDesc(null, define, null, modelCode + ":GET-polish", ""))
                    .respExample(sampleListResult)
                    .comment(innerApiDoc != null ? innerApiDoc.polish() : "fields或者查询条件可以多层级写")
                    .build());
        }

        if (isOverridden(clazz, "httpSelect", PolishNotation.class, PolishConfig.class) && isOverridden(clazz, "httpCount", PolishNotation.class)) {
            String sampleDataJson = buildSampleDataJson(define);
            String samplePageResult = wrapResultPageJson(List.of(JSONObject.parseObject(sampleDataJson)));
            apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode + "/page", "按照波兰表达式分页查询" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.query(), RequestMethod.GET)
                    .toBuilder().checkType(auth.query().name())
                    .paramType(ParamType.MODDDEL.name()).paramCode(modelCode).paramDesc(List.of(
                            cascadeFields,
                            buildParam("from", "string", "开始下标", "开始下标，默认0", "0"),
                            buildParam("pageSize", "integer", "每页大小", "默认20", "20"),
                            buildParam("pageNo", "integer", "页码", "默认1", "1"),
                            buildParam("desc", "string", "是否倒序", "是否倒序，默认true", "true"),
                            buildParam("polish", "string", "波兰表达式", "可用字段详见模型字段，都可以用作过滤字段", "name eq 张三")))
                    .paramExample("?polish=(name eq '张三')&fields=id,name")
                    .respType(ParamType.LIST_MODDDEL.name()).respCode(modelCode)
                    .respDesc(ApiBuilder.getFieldDesc(null, define, null, modelCode + ":GET-page", ""))
                    .respExample(samplePageResult)
                    .comment(innerApiDoc != null ? innerApiDoc.page() : "fields或者查询条件可以多层级写")
                    .build());
        }

        buildStructureEndpoints(clazz, define, modelCode, apiList);

        var excelAnno = (ModddelExcel) clazz.getAnnotation(ModddelExcel.class);
        if (excelAnno != null && isOverridden(clazz, "httpInsert", List.class)) {
            buildExcelApis( auth, allowUser, innerApiDoc, define, preUrl, modelCode, apiList);
        }
    }



    private static void buildStructureEndpoints(Class clazz, IReadOnlyDefine define, String modelCode, List<ModddelApi> apiList) {
        var auth = clazz == null ? null : (Authorize) clazz.getAnnotation(Authorize.class);
        var allowUser = clazz == null ? null : (AllowUser) clazz.getAnnotation(AllowUser.class);
        var innerApiDoc = clazz == null ? null : (InnerApiDoc) clazz.getAnnotation(InnerApiDoc.class);
        var preUrl = "/modddels/";

        apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode + "/modddel", "查询模型结构:" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.structure(), RequestMethod.GET)
                .toBuilder().checkType(auth == null ? AuthOption.LOGIN.name() : auth.structure().name())
                .paramType(ParamType.NONE.name()).paramCode(null).paramDesc(null).paramExample(null)
                .respType(ParamType.MODDDEL.name()).respCode("modddel_define").respDesc(null)
                .respExample(wrapResultJson(new JSONObject().fluentPut("modelCode", modelCode).fluentPut("modelName", define.getModelName())))
                .comment(innerApiDoc != null ? innerApiDoc.modddel() : "模型结构接口")
                .build());

        apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode + "/api", "所有api:" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.structure(), RequestMethod.GET)
                .toBuilder().checkType(auth == null ? AuthOption.LOGIN.name() : auth.structure().name())
                .paramType(ParamType.MAP.name()).paramCode(null).paramDesc(List.of(
                        buildParam("method", "string", "GET/PUT/POST/DELETE", "可以为空，http Method", "GET"),
                        buildParam("path", "string", "接口路径", "可以为空，例如", "/modddels/" + modelCode)))
                .paramExample("?method=GET&path=/modddels/" + modelCode)
                .respType(ParamType.MODDDEL.name()).respCode("modddel_api").respDesc(null)
                .respExample(wrapResultListJson(List.of(new JSONObject().fluentPut("name", "新增" + define.getModelName()).fluentPut("path", "/modddels/" + modelCode).fluentPut("httpMethod", "POST"))))
                .comment(innerApiDoc != null ? innerApiDoc.api() : "所有API接口")
                .build());
    }

    private static void buildExcelApis(Authorize auth, AllowUser allowUser, InnerApiDoc innerApiDoc,
                                        IReadOnlyDefine define, String preUrl, String modelCode, List<ModddelApi> apiList) {
        apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode + "/excel/import", "excel导入数据" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.excelImport(), RequestMethod.POST)
                .toBuilder().paramType(ParamType.STREAM.name()).paramCode(null).paramDesc(null).paramExample(null)
                .respType(ParamType.MAP.name()).respCode(null).respDesc(null)
                .respExample(wrapResultJson(new JSONObject().fluentPut("imported", 10).fluentPut("duplicated", 0)))
                .comment(innerApiDoc != null ? innerApiDoc.importData() : "如果数据重复则报错")
                .build());

        apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode + "/excel/test-head", "测试表头" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.excelImport(), RequestMethod.POST)
                .toBuilder().paramType(ParamType.STREAM.name()).paramCode(null).paramDesc(null).paramExample(null)
                .respType(ParamType.MAP.name()).respCode(null).respDesc(null)
                .respExample(wrapResultJson(new JSONObject().fluentPut("matched", true)))
                .comment(innerApiDoc != null ? innerApiDoc.testHead() : "如果表头对应不上则报错")
                .build());

        apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode + "/excel/test-data", "测试数据" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.excelImport(), RequestMethod.POST)
                .toBuilder().paramType(ParamType.STREAM.name()).paramCode(null).paramDesc(null).paramExample(null)
                .respType(ParamType.MAP.name()).respCode(null).respDesc(null)
                .respExample(wrapResultJson(new JSONObject().fluentPut("valid", 10).fluentPut("invalid", 0)))
                .comment(innerApiDoc != null ? innerApiDoc.testData() : "会给出映射不了的数据")
                .build());

        apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode + "/excel/template", "导出表格模板：" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.excelExport(), RequestMethod.GET)
                .toBuilder().paramType(ParamType.MAP.name()).paramCode(null).paramDesc(null).paramExample(null)
                .respType(ParamType.STREAM.name()).respCode(null).respDesc(null)
                .respExample("(文件流)")
                .comment(innerApiDoc != null ? innerApiDoc.template() : "导出模板")
                .build());

        apiList.add(baseApiBuilder(auth, allowUser, preUrl + modelCode + "/excel/export", "导出表格：" + define.getModelName(), AuthOption.LOGIN, allowUser == null ? null : allowUser.excelExport(), RequestMethod.GET)
                .toBuilder().paramType(ParamType.MAP.name()).paramCode(null).paramDesc(null).paramExample(null)
                .respType(ParamType.STREAM.name()).respCode(null).respDesc(null)
                .respExample("(文件流)")
                .comment(innerApiDoc != null ? innerApiDoc.export() : "导出筛选后的数据")
                .build());
    }

    private static boolean isOverridden(Class clazz, String methodName, Class<?>... paramTypes) {
        try {
            var method = clazz.getMethod(methodName, paramTypes);
            return method.getDeclaringClass() != ValueObjectModddel.class
                    && method.getDeclaringClass() != Modddel.class;
        } catch (NoSuchMethodException e) {
            return false;
        }
    }

    // ==================== 字段描述 ====================

    private static ModddelParam buildParam(String field, String type, String name, String memo, String exampleValue) {
        var param = new ModddelParam();
        param.setField(field);
        param.setType(type);
        param.setName(name);
        param.setMemo(memo);
        param.setExampleValue(exampleValue);
        return param;
    }

    // ==================== 示例值生成 ====================

    public static JSONObject buildPostPutParamExample(List<ModddelParam> paramDesc, boolean idExternal) {
        var example = new JSONObject(true);
        for (var p : paramDesc) {
            if ("id".equals(p.getField())) {
                if (idExternal) {
                    example.put("id", "-10086");
                }
                continue;
            }
            example.put(p.getField(), ApiBuilder.buildExampleTypedValue(p));
        }
        return example;
    }

    private static Object generateDefaultValue(IReadOnlyField field) {
        String key = field.getKey();
        String ft = field.getFieldType();
        if (Tools.eq(ft, FieldType.StringField)) {
            if ("id".equals(key) || key.endsWith("Id")) return "-100";
            return field.getName();
        }
        if (Tools.eq(ft, FieldType.IntegerField)) return 0;
        if (Tools.eq(ft, FieldType.LongField)) return 0L;
        if (Tools.eq(ft, FieldType.DoubleField) || Tools.eq(ft, FieldType.CurrencyField)) return 0.0;
        if (Tools.eq(ft, FieldType.BooleanField)) return false;
        return null;
    }

    private static String buildSampleDataJson(IReadOnlyDefine define) {
        var fields = new ArrayList<IReadOnlyField>(define.getFieldMap().values());
        fields.sort((a, b) -> a.getIndex() - b.getIndex());
        JSONObject dataObj = new JSONObject(true);
        for (var field : fields) {
            if (Arrays.asList("crtId", "crtBy", "crtAt", "updId", "updBy", "updAt", "delAt").contains(field.getKey())) {
                continue;
            }
            Object value = generateDefaultValue(field);
            if (value != null) {
                dataObj.put(field.getKey(), value);
            }
        }
        return dataObj.toJSONString();
    }

    private static String wrapResultJson(Object data) {
        JSONObject result = new JSONObject(true);
        result.put("code", ModddelError.OK.code());
        result.put("message", ModddelError.OK.msg());
        result.put("data", data);
        return result.toJSONString();
    }

    private static String wrapResultListJson(List<?> list) {
        JSONObject result = new JSONObject(true);
        result.put("code", ModddelError.OK.code());
        result.put("message", ModddelError.OK.msg());
        result.put("list", list);
        return result.toJSONString();
    }

    private static String wrapResultPageJson(List<?> list) {
        JSONObject result = new JSONObject(true);
        result.put("code", ModddelError.OK.code());
        result.put("message", ModddelError.OK.msg());
        result.put("list", list);
        result.put("total", 100);
        return result.toJSONString();
    }
}
