package com.rofast.boot.modddels.config;

import com.rofast.boot.common.anno.Authorize;
import com.rofast.boot.common.anno.DomainEntity;
import com.rofast.boot.common.anno.Id;
import com.rofast.boot.common.anno.LogicDelete;
import com.rofast.boot.common.anno.field.One2Many;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.core.db.TreeDbModddel;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.modddels.config.interfaze.ModddelDict;
import com.rofast.boot.modddels.env.ModddelField;
import com.rofast.boot.modddels.env.support.IdSource;
import com.rofast.boot.modddels.env.support.SelectionItem;
import com.rofast.boot.modddels.mq.interfaze.ModddelMq;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.tools.Tools;
import lombok.*;
import lombok.extern.log4j.Log4j2;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Builder
@NoArgsConstructor
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Log4j2
@Data
@LogicDelete(false)
@Authorize()
@DomainEntity(code = "modddel-dict", name = "字典", table = "z_dict")
public class ModddelDictImpl extends TreeDbModddel<ModddelDictImpl> implements ModddelDict {

    public static final String DICT_TOPIC = "DICT_CHANGE";

    @Id(name = "字典编码", from = IdSource.EXTERNAL)
    private String id;

    @StringField(name = "字典名称", notEmpty = true, length = 128)
    private String name;

    @StringField(name = "备注", length = 512)
    private String memo;

    @One2Many(name = "字典项", refKey = "dictId")
    private List<ModddelDictItem> items;

    @Override
    public List<String> insert(List<ModddelDictImpl> datas) {
        var ids = super.insert(datas);
        publishChange(datas);
        return ids;
    }

    @Override
    public List<String> update(List<ModddelDictImpl> params) {
        var ids = super.update(params);
        publishChange(params);
        return ids;
    }

    @Override
    public void delete(List<String> ids) {
        super.delete(ids);
        publishChangeCodes(ids);
    }

    @Override
    public void runAfterRegister() {
        super.initStructure();
        var mq = this.envImplOrNull(ModddelMq.class);
        if (mq != null) {
            try {
                mq.subscribe(DICT_TOPIC, msg -> {
                    var codes = msg.split(",");
                    var codeList = new ArrayList<String>();
                    for (var c : codes) {
                        if (!Tools.isEmpty(c.trim())) {
                            codeList.add(c.trim());
                        }
                    }
                    if (!codeList.isEmpty()) {
                        load(codeList);
                    }
                });
            } catch (Exception e) {
                log.warn("字典订阅MQ topic失败: {}", e.getMessage());
            }
        } else {
            log.warn("ModddelMq未配置，字典变更不会同步到其他实例");
        }
    }


    @Override
    public void load(List<String> dictCodes) {
        if (Tools.isEmpty(dictCodes)) {
            dictCodes = new ArrayList<>(collectDictFields().keySet());
        }
        if (dictCodes.isEmpty()) {
            return;
        }
        var dictItemModel = this.env(ModddelDictItem.class);
        for (var dictCode : dictCodes) {
            var polish = new PolishNotation("(dictId eq '" + dictCode + "')");
            var datas = dictItemModel.select(polish, PolishConfig.all());
            List<SelectionItem> items = new ArrayList<>();
            if (!Tools.isEmpty(datas)) {
                for (var item : datas) {
                    items.add(new SelectionItem(item.getValue(), item.getName()));
                }
            }
            for (var define : ModddelEnvironment.gainAll()) {
                for (var field : define.getFieldMap().values()) {
                    if (field instanceof ModddelField mf && dictCode.equals(mf.getDict())) {
                        if (mf.getSelections() == null) {
                            mf.setSelections(new ArrayList<>());
                        }
                        mf.getSelections().clear();
                        mf.getSelections().addAll(items);
                        mf.setHasSelection(true);
                    }
                }
            }
        }
        log.info("字典加载完成: {}", dictCodes);
    }

    private Map<String, List<ModddelField>> collectDictFields() {
        Map<String, List<ModddelField>> dictFieldMap = new HashMap<>();
        for (var define : ModddelEnvironment.gainAll()) {
            for (var field : define.getFieldMap().values()) {
                if (field instanceof ModddelField mf && !Tools.isEmpty(mf.getDict())) {
                    dictFieldMap.computeIfAbsent(mf.getDict(), k -> new ArrayList<>()).add(mf);
                }
            }
        }
        return dictFieldMap;
    }

    private void publishChange(List<ModddelDictImpl> datas) {
        var codes = datas.stream()
                .map(ModddelDictImpl::getId)
                .filter(id -> !Tools.isEmpty(id))
                .distinct()
                .toList();
        publishChangeCodes(codes);
    }

    private void publishChangeCodes(List<String> codes) {
        if (Tools.isEmpty(codes)) {
            return;
        }
        var mq = this.envImplOrNull(ModddelMq.class);
        if (mq != null) {
            mq.publish(DICT_TOPIC, String.join(",", codes));
        }
    }

}