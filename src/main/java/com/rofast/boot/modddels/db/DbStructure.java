package com.rofast.boot.modddels.db;

import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.common.exceptions.ConfigException;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.tools.SpringUtils;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.extern.log4j.Log4j2;

/**
 * 数据库结构管理：负责表结构初始化与自检的编排（开关、warn/fail 策略）。
 * SQL 方言相关的能力（表存在性探测、DDL 生成、结构差异计算）委托给 DbRepository 实现。
 */
@Log4j2
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ValueObject(code = "modddel-db-structure", name = "数据库结构管理")
public class DbStructure extends ValueObjectModddel<DbStructure> {

    public void initStructure(IReadOnlyDefine define) {
        var repository = this.gainDbRepository();
        if (!repository.tableExists(define.getTable())) {
            var ddl = repository.generateDDL(define);
            log.info("将执行语句：" + ddl);
            repository.getJdbcTemplate().execute(ddl);
            return;
        }
        if (isCheckEnabled()) {
            checkFieldConsistency(define);
        }
    }

    private boolean isCheckEnabled() {
        var prop = SpringUtils.getProperty("modddels.structure.check");
        return prop == null || !"false".equalsIgnoreCase(prop);
    }

    private String getMismatchAction() {
        var prop = SpringUtils.getProperty("modddels.structure.mismatch-action");
        return prop == null ? "warn" : prop;
    }

    private void checkFieldConsistency(IReadOnlyDefine define) {
        var diffs = this.gainDbRepository().checkStructure(define);
        if (diffs.isEmpty()) {
            return;
        }
        var action = getMismatchAction();
        if ("fail".equalsIgnoreCase(action)) {
            var msg = "表 " + define.getTable() + " 结构与模型定义不一致，启动终止:\n" + String.join("\n", diffs);
            throw new ConfigException(msg);
        }
        log.warn("表 {} 结构与模型定义不一致:", define.getTable());
        for (var d : diffs) {
            log.warn("{}", d);
        }
    }
}