package com.rofast.boot.modddels.env;

import com.rofast.boot.common.anno.Authorize;
import com.rofast.boot.common.anno.field.LongField;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import com.rofast.boot.common.anno.Comment;
import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.common.anno.field.BooleanField;
import com.rofast.boot.common.anno.field.IntegerField;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.modddels.env.support.IdSource;
import com.rofast.boot.modddels.env.support.ModddelType;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.env.support.StorageType;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishNotation;
import lombok.*;

import java.util.*;

@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Data
@Authorize
@ValueObject(name = "模型定义", code = "modddel-define")
public class ModddelDefine extends ValueObjectModddel<ModddelDefine> implements IReadOnlyDefine {

    @StringField(name = "模型编码", notEmpty = true)
    private String modelCode;

    @StringField(name = "数据库表名")
    private String table;

    @StringField(name = "id来源", notEmpty = true, selection = IdSource.class)
    private String idFrom;

    @LongField(name = "ID策略相关：步长（号段模式专用）")
    private Long idStep;

    @Comment("ID策略相关：前缀，默认modelCode，用于计数（号段模式/Redis自增专用）")
    @StringField(name = "前缀")
    private String idPrefix;

    @Comment("ID策略相关：是否保留前缀")
    @BooleanField(name = "是否保留前缀")
    private Boolean idKeepPrefix;

    @Comment("ID策略相关：定长补零位数，0表示不补零（号段模式/Redis自增专用）")
    @IntegerField(name = "ID补零位数")
    private Integer idPadLength;

    @StringField(name = "模型类型", selection = ModddelType.class)
    private String type;

    @Comment("存储方式")
    @StringField(name = "存储方式", selection = StorageType.class)
    private String storage;

    @StringField(name = "模型名称", notEmpty = true)
    private String modelName;

    @StringField(name = "模型排序")
    private String sort;

    @Comment("二级模型的时候用到的")
    @StringField(name = "模型分类键")
    private String categoryKey;

    @Comment("数据库类模型用到的")
    @BooleanField(name = "模型是否有逻辑删除")
    private Boolean logicDelete = false;

    @Comment("是否参与多租户隔离")
    @BooleanField(name = "租户隔离")
    private Boolean tenantIsolated = false;

    @IntegerField(name = "模型层级（1或者2）")
    private Integer level;

    @StringField(name = "excel表sheet名")
    private String excelSheetName;

    @IntegerField(name = "excel批次数量")
    private Integer excelBatchCount;

    @IntegerField(name = "excel错误条数")
    private Integer excelErrorCount;

    @IntegerField(name = "excel标题行号")
    private Integer excelTitleRow;

    @StringField(name = "备注")
    private String memo;

    @Override
    public String getId() {
        return modelCode;
    }

    @Override
    public void setId(String id) {
        this.modelCode = id;
    }

    @Comment("默认字段")
    private List<String> defaultFields = new ArrayList<>();

    @Comment("向量字段")
    private List<String> vectorFields = new ArrayList<>();

    @Comment("辅助字段，字段表")
    private Map<String, ModddelField> fieldMap = new HashMap<>();

    @Override
    public List<ModddelDefine> httpSelectByIds(List<String> ids, String fields) {
        return selectByIds(ids, fields);
    }

    @Override
    public List<ModddelDefine> httpSelect(PolishNotation polish, PolishConfig config) {
        return select(polish, config);
    }

    @Override
    public Long httpCount(PolishNotation polishNotation) {
        return count(polishNotation);
    }
    @Override
    public List<ModddelDefine> selectByIds(List<String> ids, String fields) {
        var res = new LinkedList<ModddelDefine>();
        for (var id : ids) {
            var model = ModddelEnvironment.gainModel(id.trim());
            if (model instanceof ModddelDefine define) {
                res.add(define);
            }
        }
        return res;
    }

    @Override
    public List<ModddelDefine> select(PolishNotation polish, PolishConfig config) {
        var all = new ArrayList<>(ModddelEnvironment.gainAll());
        all.removeIf(a -> !polish.test(a));
        if (!config.getSorts().isEmpty() && "modelCode".equals(config.getSorts().get(0).getKey())) {
            all.sort((a, b) -> config.getSorts().get(0).getValue() ? b.getModelCode().compareTo(a.getModelCode()) : a.getModelCode().compareTo(b.getModelCode()));
        }
        if (all.size() <= config.getFrom()) {
            return List.of();
        }
        int end = Math.min(config.getFrom() + config.getSize(), all.size());
        return all.subList(config.getFrom(), end).stream().map(ModddelDefine.class::cast).toList();
    }

    @Override
    public Long count(PolishNotation polish) {
        var all = new ArrayList<>(ModddelEnvironment.gainAll());
        return (long) all.size();
    }



    public void freeze() {
        this.defaultFields = List.copyOf(this.defaultFields);
        this.vectorFields = List.copyOf(this.vectorFields);
        this.fieldMap.values().forEach(ModddelField::freeze);
        this.fieldMap = Map.copyOf(this.fieldMap);
    }
}
