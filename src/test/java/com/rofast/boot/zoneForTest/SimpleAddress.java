package com.rofast.boot.zoneForTest;


import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.common.anno.field.IntegerField;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
@ValueObject(name = "地址", code = "simple-address")
public class SimpleAddress extends ValueObjectModddel<SimpleAddress> {

    @StringField(name = "街道")
    private String street;

    @StringField(name = "城市")
    private String city;

    @IntegerField(name = "邮编")
    private Integer zipCode;
}
