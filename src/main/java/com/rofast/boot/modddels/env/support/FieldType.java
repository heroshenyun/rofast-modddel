package com.rofast.boot.modddels.env.support;

import com.rofast.boot.modddels.env.interfaze.Selection;

import java.util.List;

public enum FieldType implements Selection {
    BooleanField,
    DoubleField,

    CurrencyField,
    IntegerField,
    LongField,

    StringField,

    TimeField,
    ListStrField,

    ListField,
    ObjectField,

    Many2One,
    One2Many,
    One2One,
    Many2Many,
    VectorField;


    @Override
    public List<SelectionItem> getSelections() {
        return List.of(
                new SelectionItem(BooleanField, "布尔"),
                new SelectionItem(DoubleField, "浮点数"),
                new SelectionItem(CurrencyField, "货币"),
                new SelectionItem(IntegerField, "整数"),
                new SelectionItem(LongField, "长整数"),
                new SelectionItem(StringField, "字符串"),
                new SelectionItem(TimeField, "时间"),
                new SelectionItem(ListStrField, "字符串列表"),
                new SelectionItem(ListField, "列表"),
                new SelectionItem(ObjectField, "对象"),
                new SelectionItem(Many2One, "多对一"),
                new SelectionItem(One2Many, "一对多"),
                new SelectionItem(One2One, "一对一"),
                new SelectionItem(Many2Many, "多对多"),
                new SelectionItem(VectorField, "向量字段")
        );
    }
}
