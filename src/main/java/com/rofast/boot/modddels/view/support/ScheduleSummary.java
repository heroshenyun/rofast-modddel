package com.rofast.boot.modddels.view.support;

import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.common.anno.field.IntegerField;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import lombok.Data;

@Data
@ValueObject(code = "schedule-summary", name = "日程摘要")
public class ScheduleSummary extends ValueObjectModddel<ScheduleSummary> {

    @IntegerField(name = "年")
    private Integer year;

    @IntegerField(name = "月")
    private Integer month;

    @StringField(name = " polish表达式")
    private String polish;

    @StringField(name = "日期")
    private String date;

    @StringField(name = "类型")
    private String type;

    @IntegerField(name = "数量")
    private Integer count;

    @StringField(name = "备注")
    private String memo;

}
