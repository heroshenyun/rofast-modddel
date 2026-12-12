package com.rofast.boot.modddels.config;

import com.rofast.boot.common.anno.Authorize;
import com.rofast.boot.common.anno.Comment;
import com.rofast.boot.common.anno.DomainEntity;
import com.rofast.boot.common.anno.Id;
import com.rofast.boot.common.anno.LogicDelete;
import com.rofast.boot.common.anno.field.IntegerField;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.core.db.DbModddel;
import com.rofast.boot.modddels.env.support.IdSource;
import com.rofast.boot.modddels.mq.interfaze.ModddelMq;
import com.rofast.boot.tools.Tools;
import lombok.*;

import java.util.List;

@Builder
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Data
@LogicDelete(false)
@Authorize()
@DomainEntity(code = "modddel-dict-item", name = "字典项", table = "z_dict_item")
public class ModddelDictItem extends DbModddel<ModddelDictItem> {

    @Comment("内部维护，格式：dictId:value")
    @Id(name = "选项ID", from = IdSource.EXTERNAL)
    private String id;

    @StringField(name = "字典编码", notEmpty = true, length = 64)
    private String dictId;

    @StringField(name = "选项值", notEmpty = true, length = 128)
    private String value;

    @StringField(name = "选项名称", notEmpty = true, length = 255)
    private String name;

    @IntegerField(name = "排序", notEmpty = true)
    private Integer sort;

    @StringField(name = "自定义属性值")
    private String property;

    @Override
    public List<String> insert(List<ModddelDictItem> datas) {
        for (var data : datas) {
            data.setId(data.getDictId() + ":" + data.getValue());
        }
        var ids = super.insert(datas);
        publishDictChange(datas);
        return ids;
    }

    @Override
    public List<String> update(List<ModddelDictItem> params) {
        var ids = super.update(params);
        publishDictChange(params);
        return ids;
    }

    @Override
    public void delete(List<String> ids) {
        super.delete(ids);
        var dictCodes = ids.stream()
                .filter(id -> id.contains(":"))
                .map(id -> id.substring(0, id.indexOf(":")))
                .distinct()
                .toList();
        publishDictChangeCodes(dictCodes);
    }

    private void publishDictChange(List<ModddelDictItem> datas) {
        var dictCodes = datas.stream()
                .map(ModddelDictItem::getDictId)
                .filter(dictId -> !Tools.isEmpty(dictId))
                .distinct()
                .toList();
        publishDictChangeCodes(dictCodes);
    }

    private void publishDictChangeCodes(List<String> dictCodes) {
        if (Tools.isEmpty(dictCodes)) {
            return;
        }
        var mq = this.envImplOrNull(ModddelMq.class);
        if (mq != null) {
            mq.publish(ModddelDictImpl.DICT_TOPIC, String.join(",", dictCodes));
        }
    }

    @Override
    public void runAfterRegister() {
        super.initStructure();
    }
}