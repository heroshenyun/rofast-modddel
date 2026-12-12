package com.rofast.boot.modddels.http;

import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.modddels.http.support.ParamDataType;
import lombok.*;

@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Data
@ValueObject(name = "API参数描述", code = "modddel-param")
public class ModddelParam extends ValueObjectModddel<ModddelParam> {

    @StringField(name = "字段名", notEmpty = true)
    private String field;

    @StringField(name = "类型", notEmpty = true, selection = ParamDataType.class)
    private String type;

    @StringField(name = "名称", notEmpty = true)
    private String name;

    @StringField(name = "备注")
    private String memo;

    @StringField(name = "示例值")
    private String exampleValue;
}
