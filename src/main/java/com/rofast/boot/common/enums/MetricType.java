package com.rofast.boot.common.enums;

import com.rofast.boot.modddels.env.interfaze.Selection;
import com.rofast.boot.modddels.env.support.SelectionItem;

import java.util.List;

public enum MetricType implements Selection {

    COSINE,
    EUCLIDEAN;

    @Override
    public List<SelectionItem> getSelections() {
        return List.of(
                new SelectionItem(COSINE, "余弦距离"),
                new SelectionItem(EUCLIDEAN, "欧氏距离")
        );
    }
}
