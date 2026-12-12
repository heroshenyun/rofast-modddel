package com.rofast.boot.modddels.http.support;

import com.rofast.boot.modddels.env.interfaze.Selection;
import com.rofast.boot.modddels.env.support.SelectionItem;

import java.util.List;

public enum BlackListType implements Selection {
    ALL, BEFORE;

    @Override
    public List<SelectionItem> getSelections() {
        return List.of(
                new SelectionItem(ALL, "遇到userId相同的即封禁"),
                new SelectionItem(BEFORE, "遇到expireAt小于等于下一个捕获的，即封禁；封禁之后对新产生的token不产生影响")
        );
    }
}
