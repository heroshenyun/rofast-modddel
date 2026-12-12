package com.rofast.boot.modddels.ws.support;

import com.rofast.boot.modddels.env.interfaze.Selection;
import com.rofast.boot.modddels.env.support.SelectionItem;

import java.util.List;

public enum RofastWsMsgType implements Selection {

    ask,

    answer,

    notice,

    ping,

    pong;

    @Override
    public List<SelectionItem> getSelections() {
        return List.of(
                new SelectionItem(ask, "请求"),
                new SelectionItem(answer, "响应"),
                new SelectionItem(notice, "通知"),
                new SelectionItem(ping, "心跳请求"),
                new SelectionItem(pong, "心跳响应")
        );
    }
}
