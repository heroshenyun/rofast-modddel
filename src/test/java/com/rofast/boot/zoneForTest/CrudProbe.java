package com.rofast.boot.zoneForTest;

import com.rofast.boot.common.anno.DomainEntity;
import lombok.Getter;
import lombok.Setter;

import java.time.LocalDateTime;
import java.util.List;

/**
 * DefaultDbRepository 单测探针模型：在 Student 基础上补充 ListStr/Time/Vector 字段，
 * 模型定义由测试程序化构造并经 putModelDefine 注入，不走类扫描。
 */
@Getter
@Setter
@DomainEntity(name = "CRUD探针", code = "crud-probe")
public class CrudProbe extends Student {

    private List<String> tags;

    private LocalDateTime crtAt;

    private String embedding;

    private String status;
}