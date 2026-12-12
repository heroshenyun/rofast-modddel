package com.rofast.boot.modddels.http.support;

import com.rofast.boot.modddels.env.interfaze.Selection;
import com.rofast.boot.modddels.env.support.SelectionItem;

import java.util.List;


public enum AuthOption implements Selection {

    NONE,

    LOGIN,
    SIGN,
    BOTH,

    INNER,

    FORBIDDEN;

    @Override
    public List<SelectionItem> getSelections() {
        return List.of(
                new SelectionItem( NONE, "空"),
                new SelectionItem( LOGIN, "登录"),
                new SelectionItem( SIGN, "签名认证"),
                new SelectionItem( BOTH, "登录或者签名认证"),
                new SelectionItem( INNER, "内部接口"),
                new SelectionItem( FORBIDDEN, "封禁")
        );
    }
}
