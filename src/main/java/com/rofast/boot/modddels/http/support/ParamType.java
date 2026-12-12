package com.rofast.boot.modddels.http.support;

import com.rofast.boot.modddels.env.interfaze.Selection;
import com.rofast.boot.modddels.env.support.SelectionItem;

import java.util.List;

public enum ParamType implements Selection {
    STRING, MAP, MODDDEL, LIST_STRING, LIST_MAP, LIST_MODDDEL, STREAM, BINARY, NONE;

    @Override
    public List<SelectionItem> getSelections() {
        return List.of(
                new SelectionItem(STRING, "String"),
                new SelectionItem(MAP, "Map"),
                new SelectionItem(MODDDEL, "Modddel"),
                new SelectionItem(LIST_STRING, "List<String>"),
                new SelectionItem(LIST_MAP, "List<Map>"),
                new SelectionItem(LIST_MODDDEL, "List<Modddel>"),
                new SelectionItem(STREAM, "文件流"),
                new SelectionItem(BINARY, "二进制流"),
                new SelectionItem(NONE, "空")
        );
    }
}
