package com.rofast.boot.modddels.ws.support;

import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.common.anno.Comment;
import com.rofast.boot.modddels.env.interfaze.Selection;
import com.rofast.boot.modddels.env.support.SelectionItem;

import java.util.List;

public enum RofastWsCtnType implements Selection {



    json,

    string,

    binary,

    none;

    @Override
    public List<SelectionItem> getSelections() {
        return List.of(
                new SelectionItem(json, "JSON 格式"),
                new SelectionItem(string, "纯文本格式"),
                new SelectionItem(binary, "二进制格式（Base64 编码）"),
                new SelectionItem(none, "无内容")
        );
    }
}
