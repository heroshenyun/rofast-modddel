package com.rofast.boot.modddels.http.handler;

import com.alibaba.excel.context.AnalysisContext;
import com.alibaba.excel.event.AnalysisEventListener;
import com.alibaba.excel.util.ListUtils;
import com.alibaba.fastjson2.JSON;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyField;
import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.modddels.http.support.KeyValue;
import lombok.extern.log4j.Log4j2;

import java.lang.reflect.Method;
import java.util.*;

@Log4j2
public class NoModelDataListener<T extends Modddel> extends AnalysisEventListener<Map<Integer, String>> {

    private T modelEnv;

    private IReadOnlyDefine define;

    private int BATCH_COUNT = 5;

    private int MAX_ERROR_COUNT = 10;

    public NoModelDataListener(T modelEnv, boolean testHead, boolean testData) throws NoSuchMethodException {
        this.modelEnv = modelEnv;
        this.testHead = testHead;
        this.testData = testData;
        this.fieldSetter = modelEnv.getClass().getMethod("excelImportSetter", Integer.class, String.class, String.class);
        this.define = modelEnv.gainModel();
        if(this.define.getExcelSheetName() == null) {
            throw new BusinessException("模型没有使用@ModddelExcel注解，无法使用导入导出功能");
        }
        this.BATCH_COUNT = define.getExcelBatchCount();
        this.MAX_ERROR_COUNT = define.getExcelErrorCount();
        this.excelTitleRow = define.getExcelTitleRow() == null ? 1 : define.getExcelTitleRow();
    }



    private List<T> cachedDataList = ListUtils.newArrayListWithExpectedSize(BATCH_COUNT);

    private final Method fieldSetter;

    private boolean testHead = false;

    private boolean testData = false;

    private int excelTitleRow;

    public int maxIndex = 0;
    private final Map<Integer, String> numMapName = new HashMap<>();
    private final Map<Integer, IReadOnlyField> numMapField = new HashMap<>();

    public final List<Map.Entry<Integer,String>> unMapColumnEntries = new LinkedList<>();

    public final List<List<KeyValue>> problemDatas = new LinkedList<>();

    private int currentRowNum = 1;

    private boolean headerParsed = false;


    @Override
    public void invokeHeadMap(Map<Integer, String> headMap, AnalysisContext context) {
        log.info("invokeHeadMap被调用(Excel第1行), headMap={}", JSON.toJSONString(headMap));
        
        if (excelTitleRow <= 0) {
            log.info("excelTitleRow={}，不解析表头", excelTitleRow);
            return;
        }
        
        if (excelTitleRow != 1) {
            log.info("excelTitleRow={}，第1行不是标题行，跳过invokeHeadMap", excelTitleRow);
            return;
        }
        
        if (headMap == null || headMap.isEmpty()) {
            log.warn("invokeHeadMap 收到的表头数据为空");
            return;
        }
        
        log.info("解析到表头行（Excel第1行）:{}", JSON.toJSONString(headMap));
        buildFieldMap(headMap);
        headerParsed = true;
    }

    @Override
    public void invoke(Map<Integer, String> raw, AnalysisContext context) {
        currentRowNum++;
//        log.info("invoke被调用, currentRowNum={}, headerParsed={}, raw={}", currentRowNum, headerParsed, JSON.toJSONString(raw));
        
        if (testHead && headerParsed) {
            return;
        }
        
        if (testData && problemDatas.size() > MAX_ERROR_COUNT) {
            return;
        }

        if (excelTitleRow > 0 && !headerParsed) {
            if (currentRowNum < excelTitleRow) {
                log.info("跳过第{}行数据，等待第{}行表头", currentRowNum, excelTitleRow);
                return;
            } else if (currentRowNum == excelTitleRow) {
                log.info("在第{}行解析表头:{}", currentRowNum, JSON.toJSONString(raw));
                buildFieldMap(raw);
                headerParsed = true;
                return;
            }
        }

        if (testHead) {
            return;
        }

        log.info("解析到一条数据（Excel第{}行）:{}", currentRowNum, JSON.toJSONString(raw));
        var data = buildEntity(raw);
        cachedDataList.add(data);
        if (cachedDataList.size() >= BATCH_COUNT) {
            if(!testData) {
                modelEnv.excelImport(this.cachedDataList);
            }

            cachedDataList = ListUtils.newArrayListWithExpectedSize(BATCH_COUNT);
        }
    }

    private T buildEntity(Map<Integer, String> raw) {
        T inst = null;
        try {
            var instMethod = modelEnv.getClass().getConstructor();
            inst = (T)instMethod.newInstance();
        } catch (Exception e) {
            log.error("excel映射报错,无法构造T实体，怀疑没有无参构造方法", e);
            throw new BusinessException(e.getMessage());
        }
        IReadOnlyField f = null;
        for(var en : raw.entrySet()) {
            Integer index = en.getKey();
            String columnName = this.numMapName.get(index);
            if(columnName == null) {
                continue;
            }
            try {
                f = this.numMapField.get(index);
                var invokeValue = fieldSetter.invoke(inst, index, columnName, en.getValue());
                if(invokeValue instanceof String errorInfo) {
                    throw new BusinessException(errorInfo);
                }
                if(Boolean.TRUE.equals(invokeValue)) {
                    continue;
                }
                if(f != null) {
                    inst.callSetter(f, en.getValue());
                }
            } catch (Exception e) {
                var fInfo = f == null ? "未知":(f.getKey() + "(" + f.getName() + ")");
                var excelRowNum = currentRowNum;
                var errorInfo = "第"+excelRowNum+"行数据, 列("+columnName+")的值("+en.getValue()+")，映射字段("+fInfo+")报错:"+ e.getMessage();
                log.error(errorInfo);
                if(testData) {
//                    var data = new LinkedList<KeyValue>();
//                    for(int i = 0; i <= maxIndex; i ++) {
//                        var v = raw.get(i);
//                        if(v != null) {
//                            data.add(new KeyValue(this.numMapName.get(i), v));
//                        }
//
//                    }
//                    data.add();
                    problemDatas.add(List.of(new KeyValue("报错信息", errorInfo)));
                    break;
                } else {
                    log.error("解析excel报错：", e);
                    throw new BusinessException(errorInfo);
                }
            }
        }
        return inst;

    }

    private void buildFieldMap(Map<Integer, String> data) {
        var fieldMap = this.define.getFieldMap();
        var nameMapField = new HashMap<String, IReadOnlyField>();
        for(var v : fieldMap.values()){
            nameMapField.put(v.getName(), v);
        }


        for(var en : data.entrySet()) {
            var key = en.getKey();
            if(key > this.maxIndex) {
                this.maxIndex = key;
            }
            if(en.getValue() == null) {
                continue;
            }
            var columnName = en.getValue().replaceAll("\\n", "").replaceAll("\\\\n","").trim();
            this.numMapName.put(key, columnName);
            var field = nameMapField.get(columnName);
            if(field != null) {
                this.numMapField.put(key, field);
            } else {
                unMapColumnEntries.add(en);
            }
        }
        modelEnv.excelImportColumns(unMapColumnEntries, fieldMap, this.numMapField);
        unMapColumnEntries.removeIf(entry -> numMapField.containsKey(entry.getKey()));
        log.info("等待补充映射的列（请重写excelImportColumns方法）：{}", unMapColumnEntries);
    }

    @Override
    public void doAfterAllAnalysed(AnalysisContext context) {
        if(!testData && !testHead) {
            modelEnv.excelImport(this.cachedDataList);
        }

        log.info("所有数据解析完成！共处理{}行数据", currentRowNum);
    }



}
