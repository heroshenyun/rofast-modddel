package com.rofast.boot.zoneForTest;

import com.rofast.boot.modddels.env.interfaze.Selection;
import com.rofast.boot.modddels.env.support.SelectionItem;

import java.util.List;

public enum Stage implements Selection {
    PRIMARY, MIDDLE, HIGH;

    @Override
    public List<SelectionItem> getSelections() {
        return List.of(
                new SelectionItem(PRIMARY, "小学"),
                new SelectionItem(MIDDLE, "初中"),
                new SelectionItem(HIGH, "高中")
        );
    }
}
