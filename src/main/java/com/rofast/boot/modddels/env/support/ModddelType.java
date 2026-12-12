package com.rofast.boot.modddels.env.support;

import com.rofast.boot.modddels.env.interfaze.Selection;

import java.util.List;

@SuppressWarnings("unused")
public enum ModddelType implements Selection {

    ENTITY, VALUE_OBJECT;

    @Override
    public List<SelectionItem> getSelections() {
        return List.of(
                new SelectionItem(ENTITY, "实体"),
                new SelectionItem(VALUE_OBJECT, "值对象")
        );
    }
}
