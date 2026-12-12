package com.rofast.boot.core.db;

import com.rofast.boot.core.LocalModddel;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.common.exceptions.CodingException;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.tools.ThreadLocalTools;
import lombok.Getter;
import lombok.Setter;
import lombok.ToString;

import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;


/**
 * 带内存缓存的数据库模型类。
 * 此类的主要目的是将数据存储在数据库中并缓存在内存中，以便根据ID快速检索。
 *
 * @param <T> 继承 DbModddelWithMemory 的模型类类型
 */
@Getter
@Setter
@ToString
@SuppressWarnings({"rawtypes", "unused", "unchecked"})
public abstract class DbModddelWithLocal<T extends DbModddelWithLocal> extends DbModddel<T>  {


    /**
     * 更新数据库和内存中的记录列表。
     *
     * @param params 待更新的记录列表。
     * @return 已更新记录的ID列表。
     */
    @Override
    public List<String> update(List<T> params) {
        // 检查写权限
        var ids = params.stream().map(Modddel::getId).collect(Collectors.toList());
        checkWritePermission(ids);

        var model = this.gainModel();
        for (T t : params) {
            if (t.getId() == null) {
                throw new ParamDisallowedException("更新的时候每个模型都必须传递IDID");
            }
            this.gainMemoryRepository().delete(model, Collections.singletonList(t.getId()));
            String auditBy = ThreadLocalTools.gainAuditBy();
            if (auditBy != null) {
                t.setUpdBy(auditBy);
            }
            if (ThreadLocalTools.getUserId() != null) {
                t.setUpdId(ThreadLocalTools.getUserId());
            }
            t.setUpdAt(LocalDateTime.now());
            this.gainDbRepository().update(model, t);
            this.gainMemoryRepository().delete(model, Collections.singletonList(t.getId()));
        }
        return params.stream().map(Modddel::getId).collect(Collectors.toList());
    }

    /**
     * 根据ID从数据库和内存中删除记录列表。
     *
     * @param ids 待删除记录的ID列表。
     */
    @Override
    public void delete(List<String> ids) {
        // 检查写权限
        checkWritePermission(ids);

        this.gainMemoryRepository().delete(gainModel(), ids);
        super.delete(ids);
        this.gainMemoryRepository().delete(gainModel(), ids);
    }

    /**
     * 根据ID从数据库和内存中查询记录。
     *
     * @param ids ID列表。
     * @param fields      待查询的指定字段。
     * @return 匹配ID和字段的记录列表。
     */
    @Override
    public List<T> selectByIds(List<String> ids, String fields) {
        var model = gainModel();
        List<LocalModddel> res = this.gainMemoryRepository().getByIds(model, ids);
        if (res.size() == ids.size()) {
            return res.stream().map(r -> (T) r).collect(Collectors.toList());
        }
        var allFields = String.join(",", model.getFieldMap().keySet());
        var dbRes = super.selectByIds(ids, allFields);
        var params = dbRes.stream().map(d -> (LocalModddel) d).toList();
        if (params.isEmpty()) {
            return new ArrayList<>();
        }
        for (var param : params) {
            List<LocalModddel> cache = this.gainMemoryRepository()
                    .getByIds(model, Collections.singletonList(param.getId()));
            try {
                if (cache.isEmpty()) {
                    this.gainMemoryRepository().insert(model, List.of(param));
                } else {
                    this.gainMemoryRepository().update(model, List.of(param));
                }
            } catch (CloneNotSupportedException e) {
                throw new CodingException("模型不支持克隆" + model.getModelCode());
            }
        }

        return dbRes;
    }

}
