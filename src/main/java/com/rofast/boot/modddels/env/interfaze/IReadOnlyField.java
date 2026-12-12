package com.rofast.boot.modddels.env.interfaze;

import com.rofast.boot.modddels.env.support.SelectionItem;

import java.lang.reflect.Method;
import java.util.List;

@SuppressWarnings("rawtypes")
public interface IReadOnlyField {
    String getKey();
    String getName();
    String getFieldType();
    Boolean getUseDefault();
    Object getDefaultValue();
    String getSqlKey();
    Boolean getNotEmpty();
    String getRefKey();
    String getRefModel();
    Boolean getOwning();
    Boolean getNeverUpdate();
    Boolean getUnique();
    Boolean getDbIndex();
    Integer getIndex();
    Integer getLength();

    Method getGetter();
    Method getSetter();
    Boolean getHasSelection();
    String getMemo();
    List<SelectionItem> getSelections();
    String getDict();
    Class getClazz();
    String getMetricType();
}
