package com.rofast.boot.modddels.http.support;

import com.rofast.boot.modddels.env.interfaze.Selection;
import com.rofast.boot.modddels.env.support.SelectionItem;

import java.util.List;

public enum ParamDataType implements Selection {

    STRING,
    INTEGER,
    FLOAT,
    BOOLEAN,
    ARRAY,
    OBJECT;

    @Override
    public List<SelectionItem> getSelections() {
        return List.of(
                new SelectionItem(STRING, "字符串"),
                new SelectionItem(INTEGER, "整数"),
                new SelectionItem(FLOAT, "浮点数"),
                new SelectionItem(BOOLEAN, "布尔"),
                new SelectionItem(ARRAY, "数组"),
                new SelectionItem(OBJECT, "对象")
        );
    }
}
