package com.rofast.boot.modddels.http;

import com.alibaba.excel.EasyExcel;
import com.alibaba.excel.util.ListUtils;
import com.alibaba.excel.util.MapUtils;
import com.alibaba.fastjson.JSON;
import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.common.result.ModddelError;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import com.rofast.boot.modddels.http.handler.NoModelDataListener;
import com.rofast.boot.modddels.http.support.KeyValue;
import com.rofast.boot.common.result.Result;
import com.rofast.boot.env.support.IModddelEnvironment;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishNotation;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.log4j.Log4j2;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.lang.reflect.Method;
import java.net.URLEncoder;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;

@Log4j2
@SuppressWarnings({"rawtypes","unchecked"})
@ValueObject(code = "modddel-excel", name = "excel操作器")
public class ModddelExcel extends ValueObjectModddel<ModddelExcel> {

    /**
     * 写数据
     * @param env modddel环境
     * @param response HttpServletResponse 对象
     * @param modelCode 模型编码
     * @param polishNotation 波兰表达式，用于筛选数据
     */
    public void writeToWeb(IModddelEnvironment env, HttpServletResponse response, String modelCode, PolishNotation polishNotation, boolean template) {
        var modelEnv = env.env(modelCode);
        var define = modelEnv.gainModel();
        var columns = exportHead(modelEnv, define);
        var heads = columns.stream().map(kv -> kv.key()).map(List::of).toList();
        //暂时的写就是一次性拿出来
        List<List<Object>> datas = new LinkedList<>();
        if(!template) {
            datas = loadData(modelEnv, polishNotation, columns);
        }
        // 这里注意 有同学反应使用swagger 会导致各种问题，请直接用浏览器或者用postman
        try {
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet");
            response.setCharacterEncoding("utf-8");
            // 这里URLEncoder.encode可以防止中文乱码 当然和easyexcel没有关系
            String fileName = URLEncoder.encode(define.getModelName() + "导出于" + LocalDateTime.now(), "UTF-8").replaceAll("\\+", "%20");
            response.setHeader("Content-disposition", "attachment;filename*=utf-8''" + fileName + ".xlsx");
            // 这里需要设置不关闭流
            EasyExcel.write(response.getOutputStream())
                    .autoCloseStream(Boolean.FALSE)
                    .sheet(define.getExcelSheetName())
                    .head(heads)
                    .doWrite(datas);
        } catch (Exception e) {
            // 重置response
            response.reset();
            response.setContentType("application/json");
            response.setCharacterEncoding("utf-8");
            Map<String, String> map = MapUtils.newHashMap();
            map.put("status", "failure");
            map.put("message", "下载文件失败" + e.getMessage());
            try {
                response.getWriter().println(JSON.toJSONString(map));
            } catch (IOException ex) {
                throw new RuntimeException(ex);
            }
        }
    }

    private List<List<Object>> loadData(Modddel modelEnv, PolishNotation polishNotation, List<KeyValue> columns) {
        List<List<Object>> list = new ArrayList<>();
        List<Modddel> datas = modelEnv.select(polishNotation, PolishConfig.all());
        try{
            for(var data : datas) {
                var listItem = new ArrayList<>();
                for(var c : columns) {
                    var value = c.value() == null ? null : ((Method)c.value()).invoke(data);
                    value = data.excelExportGetter(c, value);
                    listItem.add(value);

                }

                list.add(listItem);
            }
            return list;
        }catch (Exception e) {
            throw new BusinessException("设置excel值的时候出错" + e.getMessage());
        }

    }

    /**
     * 写数据
     * @param env modddel环境
     * @param fileName 文件名
     * @param modelCode 模型编码
     * @param polishNotation 波兰表达式，用于筛选数据
     */
    public void writeToFile(IModddelEnvironment env, String fileName, String modelCode, PolishNotation polishNotation) {
        var modelEnv = env.env(modelCode);
        var define = modelEnv.gainModel();
        var columns = exportHead(modelEnv, define);
        var heads = columns.stream().map(kv -> kv.key()).map(List::of).toList();
        var list = loadData(modelEnv, polishNotation, columns);
        EasyExcel.write(fileName).head(heads).sheet(define.getExcelSheetName()).doWrite(list);
    }

    private List<KeyValue> exportHead(Modddel modelEnv, IReadOnlyDefine define) {
        List<KeyValue> columns = ListUtils.newArrayList();
        for(var f : define.getDefaultFields()) {
            var field = define.getFieldMap().get(f);
            columns.add(new KeyValue(field.getName(), field.getGetter()));
        }
        modelEnv.excelExportColumns(define.getFieldMap(), columns);
        return columns;
    }

    public void readFile(IModddelEnvironment env, String fileName, String modelCode) {
        readFile(env, fileName, modelCode, false, false);
    }

    public Result readFromWeb(IModddelEnvironment env, MultipartFile file, String modelCode) {
        var listener = readWeb(env, file, modelCode, false, false);
        var res = Result.okWithObj(null);
        res.setMessage("成功读取"+listener.maxIndex+"条数据");
        return res;
    }

    public Result testHeadFromWeb(IModddelEnvironment env, MultipartFile file, String modelCode) {
        var listener = readWeb(env, file, modelCode, true, false);
        var res = Result.okWithObj(null);
        res.setList(listener.unMapColumnEntries);
        return res;
    }

    public Result testDataFromWeb(IModddelEnvironment env, MultipartFile file, String modelCode) {
        var listener = readWeb(env, file, modelCode, false, true);
        var res = Result.okWithObj(null);
        res.setList(listener.problemDatas);
        return res;
    }

    public Result<String> testHead(IModddelEnvironment env, String fileName, String modelCode) {
        var listener = readFile(env, fileName, modelCode, true, false);
        if(listener.unMapColumnEntries.isEmpty()) {
            return Result.okWithObj(null);
        }else {
            var res = Result.error(ModddelError.PARAM_INVALID.code(), "有表头列没有映射");
            res.setList(listener.unMapColumnEntries);
            return res;
        }
    }

    public Result<String> testData(IModddelEnvironment env, String fileName, String modelCode) {
        var listener = readFile(env, fileName, modelCode, false, true);
        if(listener.problemDatas.isEmpty()) {
            return Result.okWithObj(null);
        }else {
            var res = Result.error(ModddelError.PARAM_INVALID.code(), "有数据没解析");
            res.setList(listener.problemDatas);
            return res;
        }
    }

    private NoModelDataListener readFile(
            IModddelEnvironment env, String fileName, String modelCode, boolean testHead, boolean testData) {
        var modelEnv = env.env(modelCode);
        NoModelDataListener listener = null;
        try {
            listener = new NoModelDataListener(modelEnv, testHead, testData);
        } catch (NoSuchMethodException e) {
            throw new BusinessException("模型没有无参构造方法：" + modelCode);
        }
        var sheetName = modelEnv.gainModel().getExcelSheetName();
        if(sheetName == null){
            throw new BusinessException("模型未注解@ModddelExcel，不具备excel操作功能！");
        }else if("0".equals(sheetName)) {
            EasyExcel.read(fileName, listener).sheet().doRead();
        } else {
            EasyExcel.read(fileName, listener).sheet(sheetName).doRead();
        }
        return listener;
    }

    private NoModelDataListener readWeb(
            IModddelEnvironment env, MultipartFile file, String modelCode, boolean testHead, boolean testData) {
        var modelEnv = env.env(modelCode);
        // 这里 只要，然后读取第一个sheet 同步读取会自动finish
        NoModelDataListener listener = null;
        try {
            var sheetName = modelEnv.gainModel().getExcelSheetName();
            listener = new NoModelDataListener(modelEnv, testHead, testData);
            if(sheetName == null){
                throw new BusinessException("模型未注解@ModddelExcel，不具备excel操作功能！");
            }else if("0".equals(sheetName)) {
                EasyExcel.read(file.getInputStream(), listener).sheet().doRead();
            } else {
                EasyExcel.read(file.getInputStream(), listener).sheet(sheetName).doRead();
            }
        } catch (Exception e) {
            log.error("导入网络excel出错", e);
            throw new BusinessException("导入网络excel出错：" + e.getMessage());
        }


        return listener;
    }

}
