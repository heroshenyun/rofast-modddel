package com.rofast.boot.modddels.http.support;

import com.rofast.boot.modddels.env.interfaze.Selection;
import com.rofast.boot.modddels.env.support.SelectionItem;

import java.util.List;

public enum RespFormat implements Selection {
    LIST,DATA,NONE;

    @Override
    public List<SelectionItem> getSelections() {
        return List.of(
                new SelectionItem(LIST, "列表"),
                new SelectionItem(DATA, "对象"),
                new SelectionItem(NONE, "空")
        );
    }
}
