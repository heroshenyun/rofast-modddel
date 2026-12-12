package com.rofast.boot.modddels.env.interfaze;

import java.util.List;
import java.util.Map;

public interface IReadOnlyDefine {
    String getModelCode();
    String getTable();
    String getIdFrom();
    Long getIdStep();
    String getIdPrefix();
    Boolean getIdKeepPrefix();
    Integer getIdPadLength();
    String getType();
    String getStorage();
    String getModelName();
    String getSort();
    String getCategoryKey();
    Boolean getLogicDelete();
    Boolean getTenantIsolated();
    Integer getLevel();
    String getExcelSheetName();
    Integer getExcelBatchCount();
    Integer getExcelErrorCount();
    Integer getExcelTitleRow();
    String getMemo();
    List<String> getDefaultFields();
    List<String> getVectorFields();
    Map<String, ? extends IReadOnlyField> getFieldMap();
}
