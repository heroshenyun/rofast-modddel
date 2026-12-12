package com.rofast.boot.modddels.env.support;

import com.rofast.boot.modddels.env.interfaze.Selection;

import java.util.List;

@SuppressWarnings("unused")
public enum StorageType implements Selection {

    NONE, DB, DB_AND_REDIS;

    @Override
    public List<SelectionItem> getSelections() {
        return List.of(
                new SelectionItem(NONE, "无持久化(纯内存)"),
                new SelectionItem(DB, "数据库"),
                new SelectionItem(DB_AND_REDIS, "数据库+Redis缓存")
        );
    }

    public boolean hasDb() {
        return this == DB || this == DB_AND_REDIS;
    }

    public boolean hasRedis() {
        return this == DB_AND_REDIS;
    }
}
