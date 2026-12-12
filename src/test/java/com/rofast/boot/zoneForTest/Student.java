package com.rofast.boot.zoneForTest;

import com.rofast.boot.common.anno.DomainEntity;
import com.rofast.boot.common.anno.Id;
import com.rofast.boot.common.anno.field.BooleanField;
import com.rofast.boot.common.anno.field.DoubleField;
import com.rofast.boot.common.anno.field.IntegerField;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.core.db.TreeDbModddel;
import com.rofast.boot.polish.PolishConfig;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.util.ArrayList;
import java.util.List;


@Getter
@Setter
@ToString
@DomainEntity(name = "学生", code = "student")
public class Student extends TreeDbModddel<Student> implements IStudent{

    @Id
    private String id;

    @StringField(name = "名称", notEmpty = true)
    private String name;

    @IntegerField(name = "年纪", notEmpty = true)
    private Integer age;

    @BooleanField(name = "性别", useDefault = true, defaultValue = true)
    private Boolean man;

    @DoubleField(name = "身高")
    private Double height;

    @StringField(name = "阶段", selection = Stage.class)
    private String stage;

    private List<Student> list;


    public static void main(String[] args) {
        var config = PolishConfig.of()
                .sort("age", true)
                .sort("name", false)
                .sort("id", true);
        var s1 = new Student();
        var s2 = new Student();
        s1.setId("1");
        s2.setId("2");
        s1.setName("abc");
        s2.setName("def");
        s1.setAge(30);
        s2.setAge(30);
        var list = new ArrayList<Student>();
        list.add(s1);
        list.add(s2);
        list.sort(config::compare);
        System.out.println(list);
    }


}
