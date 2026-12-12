package com.rofast.boot.zoneForTest.dontscan;

import com.rofast.boot.common.anno.Id;
import com.rofast.boot.core.db.TreeDbModddel;
import com.rofast.boot.common.anno.DomainEntity;
import lombok.Getter;
import lombok.Setter;


@Getter
@Setter
@DomainEntity(name = "学校", code = "school")
public class School extends TreeDbModddel<School> {

    @Id
    private String id;


}
