package com.rofast.boot.env.support;

import com.rofast.boot.common.exceptions.OperationDisallowedException;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.repository.DbRepository;
import com.rofast.boot.tools.ThreadLocalTools;
import com.rofast.boot.tools.Tools;

import java.util.*;
import java.util.stream.Collectors;

@SuppressWarnings({"rawtypes"})
public class ModddelInitHelper {

    private static final String STATUS_NONE = "NONE";
    private static final String STATUS_ALIVE = "ALIVE";
    private static final String STATUS_LOGIC_DELETE = "LOGIC_DELETE";

    public static <T extends Modddel> void initData(Modddel<T> model, DbRepository dbRepository, InitData<T> initData) {
        var justInsertData = initData.justInsert();
        var insertOrUpdateData = initData.insertOrUpdate();
        if (Tools.isEmpty(justInsertData) && Tools.isEmpty(insertOrUpdateData)) {
            return;
        }
        ThreadLocalTools.set(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE, "true");
        ThreadLocalTools.set(ThreadLocalTools.MODDDEL_INIT_DATA, "true");
        try {
            processJustInsert(model, dbRepository, justInsertData);
            processInsertOrUpdate(model, dbRepository, insertOrUpdateData);
        } finally {
            ThreadLocalTools.remove(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE);
            ThreadLocalTools.remove(ThreadLocalTools.MODDDEL_INIT_DATA);
        }
    }

    private static <T extends Modddel> void processJustInsert(Modddel<T> model, DbRepository dbRepository, List<T> justInsertData) {
        if (Tools.isEmpty(justInsertData)) {
            return;
        }
        if (justInsertData.stream().anyMatch(d -> d.getId() == null)) {
            throw new OperationDisallowedException("初始化数据ID不能为空");
        }
        var keys = justInsertData.stream().map(Modddel::getId).collect(Collectors.toList());
        var statusMap = queryDataStatus(model, keys);

        for (var data : justInsertData) {
            var id = data.getId();
            var status = statusMap.getOrDefault(id, STATUS_NONE);
            if (STATUS_NONE.equals(status)) {
                model.insert(List.of(data));
            }
        }
    }

    private static <T extends Modddel> void processInsertOrUpdate(Modddel<T> model, DbRepository dbRepository, List<T> insertOrUpdateData) {
        if (Tools.isEmpty(insertOrUpdateData)) {
            return;
        }
        if (insertOrUpdateData.stream().anyMatch(d -> d.getId() == null)) {
            throw new OperationDisallowedException("初始化数据不能为空");
        }
        var keys = insertOrUpdateData.stream().map(Modddel::getId).collect(Collectors.toList());
        var statusMap = queryDataStatus(model, keys);

        for (var data : insertOrUpdateData) {
            var id = data.getId();
            var status = statusMap.getOrDefault(id, STATUS_NONE);
            switch (status) {
                case STATUS_LOGIC_DELETE -> {
                    dbRepository.restoreLogicallyDeleted(model.gainModel(), id);
                    model.update(List.of(data));
                }
                case STATUS_ALIVE -> model.update(List.of(data));
                default -> model.insert(List.of(data));
            }
        }
    }

    private static <T extends Modddel> Map<String, String> queryDataStatus(Modddel<T> model, List<String> ids) {
        if (Tools.isEmpty(ids)) {
            return Collections.emptyMap();
        }
        var define = model.gainModel();
        var result = new HashMap<String, String>();

        if (Boolean.FALSE.equals(define.getLogicDelete())) {
            var polish = new PolishNotation("( id in '${ids}')", false);
            var builtPolish = polish.build(Map.of("ids", ids));
            var config = PolishConfig.all().fields("id");
            List<T> records = model.select(builtPolish, config);
            var aliveIds = records.stream().map(Modddel::getId).collect(Collectors.toSet());
            for (var id : ids) {
                result.put(id, aliveIds.contains(id) ? STATUS_ALIVE : STATUS_NONE);
            }
            return result;
        }

        var polish = new PolishNotation("( id in '${ids}')", false);
        var builtPolish = polish.build(Map.of("ids", ids));
        builtPolish.addToSelfAnd(new PolishNotation(
                "or (delAt eq '" + Tools.NOT_DEL_STR + "')(delAt not_eq '" + Tools.NOT_DEL_STR + "')"));
        var config = PolishConfig.all().fields("id,delAt");
        List<T> records = model.select(builtPolish, config);
        var delAtField = define.getFieldMap().get("delAt");
        var foundIds = new HashSet<String>();
        for (var r : records) {
            var id = r.getId();
            foundIds.add(id);
            try {
                var delAt = r.callGetter(delAtField);
                result.put(id, Tools.NOT_DEL_TIME.equals(delAt) ? STATUS_ALIVE : STATUS_LOGIC_DELETE);
            } catch (Exception e) {
                result.put(id, STATUS_ALIVE);
            }
        }
        for (var id : ids) {
            if (!foundIds.contains(id)) {
                result.put(id, STATUS_NONE);
            }
        }
        return result;
    }
}
