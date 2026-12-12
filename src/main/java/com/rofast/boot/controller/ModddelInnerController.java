package com.rofast.boot.controller;

import com.rofast.boot.common.result.Result;
import com.rofast.boot.modddels.http.ModddelExcel;
import com.rofast.boot.modddels.http.support.RequestMethod;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.env.support.IModddelEnvironment;
import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.core.memory.support.DoubleLevel;
import com.rofast.boot.modddels.http.ModddelApi;
import com.rofast.boot.modddels.http.ModddelAuth;
import com.rofast.boot.modddels.data.ModddelApiAccessRule;
import com.rofast.boot.polish.support.Polish;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishFields;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.tools.Convertor;
import com.rofast.boot.tools.Tools;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Log4j2
@RestController
@RequestMapping("${modddels.service:}/modddels")
@SuppressWarnings({"rawtypes", "unchecked", "unused"})
public class ModddelInnerController {

    @Autowired
    private IModddelEnvironment env;
    @Autowired
    private HttpServletRequest request;

    @PostMapping("/{modelCode}")
    public Result<Object> insert(@PathVariable("modelCode") String modelCode,
                                 @RequestBody String params) {
        var api = env.env(ModddelApi.class).gainApi("POST", "/modddels/" + modelCode);
        env.env(ModddelAuth.class).authHandler(api, request, params);
        env.env(ModddelApiAccessRule.class).checkAccess(modelCode, RequestMethod.POST, "insert");
        List newParams = Convertor.toModddelList(modelCode, params);
        List ids = env.env(modelCode).httpInsert(newParams);
        return Result.okWithList(ids);
    }

    @PutMapping("/{modelCode}")
    public Result<Object> update(@PathVariable("modelCode") String modelCode,
                                 @RequestBody String params) {
        var api = env.env(ModddelApi.class).gainApi("PUT", "/modddels/" + modelCode);
        env.env(ModddelAuth.class).authHandler(api, request, params);
        env.env(ModddelApiAccessRule.class).checkAccess(modelCode, RequestMethod.PUT, "update");
        List newParams = Convertor.toModddelList(modelCode, params);
        List<Object> ids = env.env(modelCode).httpUpdate(newParams);
        return Result.okWithList(ids);
    }

    @DeleteMapping("/{modelCode}")
    public Result<Object> delete(@PathVariable("modelCode") String modelCode,
                                 @RequestParam(value = "ids") List<String> ids,
                                 @RequestParam(value = "categoryKey", required = false) String categoryKey) {
        var api = env.env(ModddelApi.class).gainApi("DELETE", "/modddels/" + modelCode);
        env.env(ModddelAuth.class).authHandler(api, request, request.getQueryString());
        env.env(ModddelApiAccessRule.class).checkAccess(modelCode, RequestMethod.DELETE, "delete");
        var modelEnv = env.env(modelCode);
        if (modelEnv instanceof DoubleLevel<?> doubleLevel) {
            doubleLevel.withCategory(categoryKey);
        }
        if(Tools.isEmpty(ids)) {
            throw new BusinessException("必须传递ID");
        }
        modelEnv.httpDelete(ids);
        return Result.okWithList(null);
    }

    @GetMapping("/{modelCode}")
    public Result<Object> selectByIds(@PathVariable("modelCode") String modelCode,
                                      @RequestParam("ids") List<String> ids,
                                      @RequestParam(value = "fields", required = false) String fields,
                                      @RequestParam(value = "categoryKey", required = false) String categoryKey) {
        var api = env.env(ModddelApi.class).gainApi("GET", "/modddels/" + modelCode);
        env.env(ModddelAuth.class).authHandler(api, request, request.getQueryString());
        env.env(ModddelApiAccessRule.class).checkAccess(modelCode, RequestMethod.GET, "select-by-ids");
        var modelEnv = env.env(modelCode);
        if (modelEnv instanceof DoubleLevel<?> doubleLevel) {
            doubleLevel.withCategory(categoryKey);
        }
        List res = modelEnv.httpSelectByIds(ids, fields);
        return Result.okWithList(res);
    }

    @GetMapping("/{modelCode}/list")
    public Result<Object> selectList(@PathVariable("modelCode") String modelCode,
                                     @RequestParam Map<String, Object> param) {
        var api = env.env(ModddelApi.class).gainApi("GET", "/modddels/" + modelCode + "/list");
        env.env(ModddelAuth.class).authHandler(api, request, request.getQueryString());
        env.env(ModddelApiAccessRule.class).checkAccess(modelCode, RequestMethod.GET, "select-list");
        String fieldsStr = (String) param.get("_fields");
        Integer from = Tools.toInteger(param.get("_from"), 0);
        Integer size = Tools.toInteger(param.get("_size"), 20);
        String sort = Tools.toString(param.get("_sort"), null);
        String desc = Tools.toString(param.get("_desc"), null);
        var newParam = Convertor.toModddel(modelCode, param);
        var res = env.env(modelCode)
                .httpSelectList( newParam, PolishConfig.of(from, size).fields(fieldsStr).sort(sort, desc));
        return Result.okWithList(res);
    }

    @GetMapping("/{modelCode}/polish")
    public Result<Object> selectByPolish(@PathVariable("modelCode") String modelCode,
                                         @RequestParam(value = "fields", required = false) String fields,
                                         @RequestParam("polish") String polish,
                                         @RequestParam(value = "from", required = false) Integer from,
                                         @RequestParam(value = "size", required = false) Integer size,
                                         @RequestParam(value = "sort", required = false) String sort,
                                         @RequestParam(value = "desc", required = false) String desc
    ) {
        var api = env.env(ModddelApi.class).gainApi("GET", "/modddels/" + modelCode + "/polish");
        env.env(ModddelAuth.class).authHandler(api, request, request.getQueryString());
        env.env(ModddelApiAccessRule.class).checkAccess(modelCode, RequestMethod.GET, "select-polish");
        from = from == null ? 0 : from;
        size = size == null ? 20 : size;
        PolishNotation polishNotation = null;
        if (!Tools.isEmpty(polish)) {
            polishNotation = new PolishNotation(polish);
        }
        var model = ModddelEnvironment.gainModel(modelCode);
        if (model == null) {
            throw new ParamDisallowedException("您请求的模型不存在:" + modelCode);
        }
        PolishFields pf = new PolishFields(fields);
        var res = env.env(modelCode)
                .httpSelect(polishNotation, PolishConfig.of(from, size).fields(pf).sort(sort, desc));
        return Result.okWithList(res);
    }

    @GetMapping("/{modelCode}/page")
    public Result<Object> selectPage(@PathVariable("modelCode") String modelCode,
                                     @RequestParam(value = "fields", required = false) String fieldsStr,
                                     @RequestParam("polish") String polish,
                                     @RequestParam(value = "pageNo", required = false) Integer pageNo,
                                     @RequestParam(value = "pageSize", required = false) Integer pageSize,
                                     @RequestParam(value = "sort", required = false) String sort,
                                     @RequestParam(value = "desc", required = false) String desc
    ) {
        var api = env.env(ModddelApi.class).gainApi("GET", "/modddels/" + modelCode + "/page");
        env.env(ModddelAuth.class).authHandler(api, request, request.getQueryString());
        env.env(ModddelApiAccessRule.class).checkAccess(modelCode, RequestMethod.GET, "select-page");
        pageNo = pageNo == null ? 1 : pageNo;
        pageSize = pageSize == null ? 20 : pageSize;

        var model = env.env(modelCode);
        if (model == null) {
            throw new ParamDisallowedException("您请求的模型不存在:" + modelCode);
        }
        PolishNotation polishNotation = new PolishNotation(polish);

        Long total = model.httpCount(polishNotation);
        if (total == 0) {
            return Result.okWithPage(new ArrayList<>(), total);
        }
        var res = model.httpSelect(polishNotation,
                PolishConfig.of((pageNo - 1) * pageSize, pageSize).fields(fieldsStr).sort(sort, desc));
        return Result.okWithPage(res, total);
    }

    @PostMapping("/{modelCode}/excel/import")
    public Result<Object> excelImport(@PathVariable("modelCode") String modelCode, MultipartFile file) {
        var api = env.env(ModddelApi.class).gainApi("POST", "/modddels/" + modelCode + "/excel/import");
        env.env(ModddelAuth.class).authHandler(api, request, null);
        env.env(ModddelApiAccessRule.class).checkAccess(modelCode, RequestMethod.POST, "excel-import");
        return env.env(ModddelExcel.class).readFromWeb(env, file, modelCode);
    }

    @PostMapping("/{modelCode}/excel/test-head")
    public Result<Object> excelTestHead(@PathVariable("modelCode") String modelCode, MultipartFile file) {
        var api = env.env(ModddelApi.class).gainApi("POST", "/modddels/" + modelCode + "/excel/test-head");
        env.env(ModddelAuth.class).authHandler(api, request, null);
        env.env(ModddelApiAccessRule.class).checkAccess(modelCode, RequestMethod.POST, "excel-test-head");
        return env.env(ModddelExcel.class).testHeadFromWeb(env, file, modelCode);
    }

    @PostMapping("/{modelCode}/excel/test-data")
    public Result<Object> excelTestData(@PathVariable("modelCode") String modelCode, MultipartFile file) {
        var api = env.env(ModddelApi.class).gainApi("POST", "/modddels/" + modelCode + "/excel/test-data");
        env.env(ModddelAuth.class).authHandler(api, request, null);
        env.env(ModddelApiAccessRule.class).checkAccess(modelCode, RequestMethod.POST, "excel-test-data");
        return env.env(ModddelExcel.class).testDataFromWeb(env, file, modelCode);
    }

    @GetMapping("/{modelCode}/excel/export")
    public void excelExport(@PathVariable("modelCode") String modelCode,
                            @RequestParam("polish") String polish,
                            HttpServletResponse response) {
        var api = env.env(ModddelApi.class).gainApi("GET", "/modddels/" + modelCode + "/excel/export");
        env.env(ModddelAuth.class).authHandler(api, request, request.getQueryString());
        env.env(ModddelApiAccessRule.class).checkAccess(modelCode, RequestMethod.GET, "excel-export");
        env.env(ModddelExcel.class).writeToWeb(env, response, modelCode, Polish.of(polish), false);
    }

    @GetMapping("/{modelCode}/excel/template")
    public void excelTemplate(@PathVariable("modelCode") String modelCode,
                              HttpServletResponse response) {
        var api = env.env(ModddelApi.class).gainApi("GET", "/modddels/" + modelCode + "/excel/template");
        env.env(ModddelAuth.class).authHandler(api, request, request.getQueryString());
        env.env(ModddelApiAccessRule.class).checkAccess(modelCode, RequestMethod.GET, "excel-template");
        env.env(ModddelExcel.class).writeToWeb(env, response, modelCode, Polish.of(""), true);
    }
}
