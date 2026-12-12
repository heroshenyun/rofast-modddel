package com.rofast.boot.modddels.data;

import com.rofast.boot.common.anno.*;
import com.rofast.boot.common.anno.field.LongField;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.core.db.DbModddel;
import com.rofast.boot.modddels.env.support.IdSource;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.modddels.data.interfaze.IdDbSegmentGenerator;
import com.rofast.boot.tools.Lock;
import com.rofast.boot.tools.Tools;
import lombok.Data;
import lombok.EqualsAndHashCode;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@EqualsAndHashCode(callSuper = true)
@Data
@LogicDelete(false)
@Tenant(false)
@DomainEntity(name = "编码生成器", code="modddel-id-db-segment", table = "z_modddel_id_segment")
public class IdDbSegmentGeneratorImpl extends DbModddel<IdDbSegmentGeneratorImpl>
        implements IdDbSegmentGenerator {

    public static final Map<String, IdDbSegmentGeneratorImpl> entityMap = new ConcurrentHashMap<>();

    @Id(name = "前缀", from = IdSource.EXTERNAL)
    private String id;

    @LongField(name = "号段开始值(含)", notEmpty = true, useDefault = true, defaultValue = 1L)
    private Long start;

    @LongField(name = "号段结束值(不含)", notEmpty = true, useDefault = true, defaultValue = 1L)
    private Long end;

    @Override
    public String nextId(Class<? extends Modddel> clazz) {
        return nextId(ModddelEnvironment.getModelCode(clazz));
    }

    @Override
    public String nextId(String modelCode) {
        var define = ModddelEnvironment.gainModel(modelCode);
        String prefix = Tools.isEmpty(define.getIdPrefix()) ? modelCode : define.getIdPrefix();
        boolean keep = Boolean.TRUE.equals(define.getIdKeepPrefix());
        long step = define.getIdStep();
        long idValue = nextIdLong(prefix, step);
        Integer padLength = define.getIdPadLength();
        String numStr = (padLength != null && padLength > 0)
                ? String.format("%0" + padLength + "d", idValue)
                : String.valueOf(idValue);
        return (keep ? prefix : "") + numStr;
    }

    public Long nextIdLong(String prefix, Long step) {
        synchronized (Lock.getLocalLock(prefix)) {
            IdDbSegmentGeneratorImpl entity = entityMap.get(prefix);
            if(entity == null) {
                entity = this.selectById(prefix, "code,start,end");
                if(entity == null) {
                    entity = new IdDbSegmentGeneratorImpl();
                    entity.setId(prefix);
                    // 因为下面肯定会加一,如果想要从1开始,这里就要写0
                    entity.setStart(0L);
                    entity.setEnd(1 + step);
                    this.insert(entity);
                } else {
                    // 从数据库加载,并且不为null,说明是第二次或者第n次从数据库加载,中间重启过,所以此段序列已经不能用(例如1-10,重启之前已经用到了5)
                    //下面设置说明舍弃现有数据库序列
                    entity.start = entity.end -1;
                }
            }

            if(entity.start >= entity.end - 1) {
                entity.setStart(entity.getStart() +1);
                entity.setEnd(entity.getStart() + step);
                this.update( entity);
            }else {
                entity.setStart(entity.getStart() + 1);
            }
            Long index = entity.start;
            entityMap.put(prefix, entity);
            return index;
        }
    }



    @Override
    public void runAfterRegister() {
        super.initStructure();
    }



}
