package com.rofast.boot.modddels.http.support;

import com.rofast.boot.modddels.env.interfaze.Selection;
import com.rofast.boot.modddels.env.support.SelectionItem;

import java.util.List;

public enum ApiType  implements Selection {

    INNER, CUSTOMIZED, SELF_DEFINED;


    @Override
    public List<SelectionItem> getSelections() {
        return List.of(
                new SelectionItem(INNER, "内置接口"),
                new SelectionItem(CUSTOMIZED, "定制接口"),
                new SelectionItem(SELF_DEFINED, "自定义的")
        );
    }
}
