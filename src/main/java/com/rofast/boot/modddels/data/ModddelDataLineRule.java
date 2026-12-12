package com.rofast.boot.modddels.data;

import com.rofast.boot.common.anno.field.ListStrField;
import com.rofast.boot.common.exceptions.OperationDisallowedException;
import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.common.anno.Comment;
import com.rofast.boot.common.anno.DomainEntity;
import com.rofast.boot.common.anno.Id;
import com.rofast.boot.common.anno.field.BooleanField;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.core.memory.SingleLevelLocalModddel;
import com.rofast.boot.modddels.data.interfaze.DataLineRuleLoader;
import com.rofast.boot.modddels.env.support.IdSource;
import com.rofast.boot.modddels.mq.interfaze.ModddelMq;
import com.rofast.boot.polish.PolishFields;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.polish.support.Polish;
import com.rofast.boot.repository.SqlDialectResolver;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.tools.ThreadLocalTools;
import com.rofast.boot.tools.Tools;
import lombok.*;
import lombok.extern.log4j.Log4j2;

import java.util.List;
import java.util.stream.Collectors;



@Log4j2
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Data
@DomainEntity( code = "modddel-data-line-rule", name = "数据行权限规则")
public class ModddelDataLineRule extends SingleLevelLocalModddel<ModddelDataLineRule> {

    private static boolean DATA_RULE_ENABLED = false;

    @Comment("规则'modelCode:roleId'")
    @Id(name = "规则ID", from = IdSource.EXTERNAL)
    protected String id;

    @Comment("波兰表达式（行级过滤条件），可用占位符{userId}/{now}/{orgCode},更多请手动前端传递，后端开头注入到ThreadLocalTools中，注意也要及时销毁")
    @StringField(name = "过滤表达式", notEmpty = true)
    private String expr;

    @Comment("不能查询不能编辑")
    @ListStrField(name = "禁止查询的字段", notEmpty = true)
    private List<String> forbiddenFields;

    @Override
    public void runAfterRegister() {
        DATA_RULE_ENABLED = "true".equalsIgnoreCase(SpringUtils.getProperty("modddels.data-rule.enabled"));
        if (!DATA_RULE_ENABLED) {
            return;
        }
        this.load();
        var mq = this.envImplOrNull(ModddelMq.class);
        if (mq != null) {
            mq.subscribe(gainModelCode() + ":reload", msg -> this.load());
            log.info("数据规则已启用发布订阅同步模式");
        } else {
            log.error("数据规则未找到MQ实现，无法跨实例同步，建议配置modddels.mq.mode=REDIS");
        }
    }

    /**
     * 广播通知所有在线实例重新加载数据规则。
     * 修改数据规则后应调用此方法，确保多实例数据一致。
     */
    public void publish() {
        var mq = this.envImplOrNull(ModddelMq.class);
        if (mq != null) {
            mq.publish(gainModelCode() + ":reload", "reload");
        }
    }

    private static int WARNING_TIMES = 0;

    private void load() {
        //加载远端的
        try {
            var remoteList = envImpl(DataLineRuleLoader.class).load();
            //无论是否加载到，先删掉现在的，
            var localList = this.select(Polish.of("(id is_not null)"));
            if(!localList.isEmpty()) {
                this.delete(localList.stream().map(ModddelDataLineRule::getId).toList());
            }
            //设置远端的
            if(!remoteList.isEmpty()) {
                this.insert(remoteList);
            }
        } catch (Exception e) {
            log.error("同步数据权限报错", e);
            WARNING_TIMES ++;
            if(WARNING_TIMES < 10) {
                log.info("没有配置数据权限，建议配置数据权限，并且实现DataLineRuleLoader接口");
            }

        }
    }

    /**
     * 获取当前角色对指定模型的行级过滤条件。
     * 将数据规则中的expr解析为PolishNotation，并替换其中的占位符。
     *
     * @param modelCode 模型编码
     * @return 行级过滤的PolishNotation，如果无需过滤则返回null
     */
    public PolishNotation getDataFilter(String modelCode) {
        if (!DATA_RULE_ENABLED) {
            return null;
        }
        // 守卫：防止数据规则模型查询自身导致递归
        if ("modddel-data-line-rule".equals(modelCode)
                || "modddel-data-access-rule".equals(modelCode)
                || "modddel-data-column-rule".equals(modelCode)) {
            return null;
        }
        // 开发者主动跳过数据规则过滤
        if (ThreadLocalTools.get(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE) != null) {
            return null;
        }
        var roleId = ThreadLocalTools.get(ThreadLocalTools.MODDDEL_ROLE_ID);
        if (Tools.isEmpty(roleId)) {
            return null;
        }
        var id = modelCode + ":" + roleId;
        var dataRule = this.selectById(id, "expr");
        if (dataRule == null || Tools.isEmpty(dataRule.getExpr())) {
            return null;
        }
        String expr = replacePlaceholders(dataRule.getExpr());
        return new PolishNotation(expr);
    }

    /**
     * 替换expr中的占位符。
     * 支持两种占位符格式（与PolishNotation保持一致）：
     * - '${key}': 字符串类型占位符，替换后自动加单引号
     * - ${key}: 数字类型占位符，替换后不加单引号
     * 内置占位符：{userId}、{now}
     * 自定义占位符：从ThreadLocalTools中查找，需前端传递并在后端注入
     *
     * @param expr 原始表达式
     * @return 替换后的表达式
     */
    private String replacePlaceholders(String expr) {
        // 匹配 '${key}' 或 ${key} 格式的占位符
        var pattern = java.util.regex.Pattern.compile("'?\\$\\{(\\w+)}'?");
        var matcher = pattern.matcher(expr);
        var sb = new StringBuilder();
        while (matcher.find()) {
            String fullMatch = matcher.group(0);  // 完整匹配，如 '${userId}' 或 ${userId}
            String key = matcher.group(1);         // 占位符名称，如 userId
            String value = resolvePlaceholder(key);
            
            // 判断原始占位符是否带单引号
            boolean hasQuotes = fullMatch.startsWith("'");
            
            // 如果值为null，替换为null；否则根据是否有单引号决定是否添加
            String replacement;
            if (value == null) {
                replacement = "null";
            } else if (hasQuotes) {
                // 已有单引号的占位符，值需要转义处理
                replacement = "'" + escapeSql(value) + "'";
            } else {
                // 没有单引号的占位符，直接替换（适合数字类型）
                replacement = value;
            }
            
            matcher.appendReplacement(sb, java.util.regex.Matcher.quoteReplacement(replacement));
        }
        matcher.appendTail(sb);
        return sb.toString();
    }

    /**
     * 方言感知的 SQL 值转义：经 SqlDialectResolver 解析当前方言，
     * 未注册任何实现时回退内置 MariaDB/MySQL 方言。
     */
    private static String escapeSql(Object value) {
        return SqlDialectResolver.dialect().escapeValue(value);
    }



    /**
     * 解析单个占位符的值
     *
     * @param key 占位符名称
     * @return 占位符值，找不到则返回null
     */
    private String resolvePlaceholder(String key) {
        return switch (key) {
            case "userId" -> Tools.toString(ThreadLocalTools.getUserId());
            case "now" -> Tools.now();
            default -> Tools.toString(ThreadLocalTools.get(key));
        };
    }

    /**
     * 获取当前角色对指定模型的禁用字段列表。
     *
     * @param modelCode 模型编码
     * @return 禁用字段列表，如果无配置则返回空列表
     */
    public List<String> getForbiddenFields(String modelCode) {
        if (!DATA_RULE_ENABLED) {
            return List.of();
        }
        if ("modddel-data-line-rule".equals(modelCode)
                || "modddel-data-access-rule".equals(modelCode)
                || "modddel-data-column-rule".equals(modelCode)) {
            return List.of();
        }
        if (ThreadLocalTools.get(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE) != null) {
            return List.of();
        }
        var roleId = ThreadLocalTools.get(ThreadLocalTools.MODDDEL_ROLE_ID);
        if (Tools.isEmpty(roleId)) {
            return List.of();
        }
        var id = modelCode + ":" + roleId;
        var dataRule = this.selectById(id, "forbiddenFields");
        if (dataRule == null || Tools.isEmpty(dataRule.getForbiddenFields())) {
            return List.of();
        }
        return dataRule.getForbiddenFields();
    }

    /**
     * 从查询结果中静默移除禁用字段。
     * 遍历结果列表，将每个对象中属于禁用字段的属性值设为 null。
     *
     * @param results 查询结果列表
     */
    public void stripForbiddenFieldsFromResults(List<?> results) {
        if (!DATA_RULE_ENABLED || Tools.isEmpty(results)) {
            return;
        }
        if (ThreadLocalTools.get(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE) != null) {
            return;
        }
        var modelCode = this.gainModelCode();
        var forbiddenFields = this.getForbiddenFields(modelCode);
        if (Tools.isEmpty(forbiddenFields)) {
            return;
        }
        var define = this.gainModel();
        for (String forbiddenField : forbiddenFields) {
            var field = define.getFieldMap().get(forbiddenField);
            if (field != null) {
                for (Object result : results) {
                    ((Modddel<?>) result).callSetter(field, null);
                }
            }
        }
    }

    /**
     * 从更新参数中静默移除禁用字段。
     * 1. 将每个对象中禁用字段的值清空（防止用户修改禁用字段）
     * 2. 从 _setNull 列表中移除禁用字段（防止用户通过置空机制间接修改）
     *
     * @param params 更新参数列表
     */
    public void stripForbiddenFieldsFromParams(List<? extends Modddel> params) {
        if (!DATA_RULE_ENABLED || Tools.isEmpty(params)) {
            return;
        }
        if (ThreadLocalTools.get(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE) != null) {
            return;
        }
        var modelCode = this.gainModelCode();
        var forbiddenFields = this.getForbiddenFields(modelCode);
        if (Tools.isEmpty(forbiddenFields)) {
            return;
        }
        var define = this.gainModel();
        for (int i = 0; i < params.size(); i++) {
            var param = params.get(i);
            for (int j = 0; j < forbiddenFields.size(); j++) {
                var field = define.getFieldMap().get(forbiddenFields.get(j));
                if (field != null) {
                    param.callSetter(field, null);
                }
            }
            if (!Tools.isEmpty(param.get_setNull())) {
                param.get_setNull().removeAll(forbiddenFields);
            }
        }
    }

    /**
     * 从 PolishFields 中移除禁用字段，影响 SQL SELECT 列和级联字段加载。
     *
     * @param fields 查询字段配置
     */
    public void stripForbiddenFieldsFromFields(PolishFields fields) {
        if (!DATA_RULE_ENABLED || fields == null) {
            return;
        }
        if (ThreadLocalTools.get(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE) != null) {
            return;
        }
        var modelCode = this.gainModelCode();
        var forbiddenFields = this.getForbiddenFields(modelCode);
        if (Tools.isEmpty(forbiddenFields)) {
            return;
        }
        fields.removeFields(forbiddenFields);
    }

    //======== 数据权限静态方法（从 Modddel.java 迁移） ==========================

    /**
     * 从查询结果中静默移除禁用字段。
     * 遍历结果列表，将每个对象中属于禁用字段的属性值设为 null。
     *
     * @param model 当前模型实例
     * @param results 查询结果列表
     */
    @SuppressWarnings("unchecked")
    public static void stripForbiddenFieldsFromResults(Modddel<?> model, List<?> results) {
        if (!DATA_RULE_ENABLED || Tools.isEmpty(results)) {
            return;
        }
        if (ThreadLocalTools.get(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE) != null) {
            return;
        }
        var forbiddenFields = model.env(ModddelDataLineRule.class).getForbiddenFields(model.gainModelCode());
        if (Tools.isEmpty(forbiddenFields)) {
            return;
        }
        var define = model.gainModel();
        for (var fieldKey : forbiddenFields) {
            var field = define.getFieldMap().get(fieldKey);
            if (field != null) {
                for (var result : results) {
                    ((Modddel<?>) result).callSetter(field, null);
                }
            }
        }
    }

    /**
     * 从更新参数中静默移除禁用字段。
     * 1. 将每个对象中禁用字段的值清空（防止用户修改禁用字段）
     * 2. 从 _setNull 列表中移除禁用字段（防止用户通过置空机制间接修改）
     *
     * @param model 当前模型实例
     * @param params 更新参数列表
     */
    public static void stripForbiddenFieldsFromParams(Modddel<?> model, List<? extends Modddel> params) {
        if (!DATA_RULE_ENABLED || Tools.isEmpty(params)) {
            return;
        }
        if (ThreadLocalTools.get(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE) != null) {
            return;
        }
        var forbiddenFields = model.env(ModddelDataLineRule.class).getForbiddenFields(model.gainModelCode());
        if (Tools.isEmpty(forbiddenFields)) {
            return;
        }
        var define = model.gainModel();
        for (var param : params) {
            for (var fieldKey : forbiddenFields) {
                var field = define.getFieldMap().get(fieldKey);
                if (field != null) {
                    param.callSetter(field, null);
                }
            }
            if (!Tools.isEmpty(param.get_setNull())) {
                param.get_setNull().removeAll(forbiddenFields);
            }
        }
    }

    /**
     * 从 PolishFields 中移除禁用字段，影响 SQL SELECT 列和级联字段加载。
     *
     * @param model 当前模型实例
     * @param fields 查询字段配置
     */
    public static void stripForbiddenFieldsFromFields(Modddel<?> model, PolishFields fields) {
        if (!DATA_RULE_ENABLED || fields == null) {
            return;
        }
        if (ThreadLocalTools.get(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE) != null) {
            return;
        }
        var forbiddenFields = model.env(ModddelDataLineRule.class).getForbiddenFields(model.gainModelCode());
        if (Tools.isEmpty(forbiddenFields)) {
            return;
        }
        fields.removeFields(forbiddenFields);
    }

    public static PolishNotation applyDataFilter(Modddel<?> model, PolishNotation polishNotation) {
        if (polishNotation != null && polishNotation.containsField("tntId")) {
            throw new ParamDisallowedException("不允许通过查询条件传递租户ID");
        }
        if (DATA_RULE_ENABLED) {
            var modelCode = model.gainModelCode();
            PolishNotation dataFilter = model.env(ModddelDataLineRule.class).getDataFilter(modelCode);
            if (dataFilter != null) {
                if (polishNotation == null) {
                    polishNotation = new PolishNotation();
                }
                polishNotation.addToSelfAnd(dataFilter);
            }
        }
        if (Boolean.TRUE.equals(model.gainModel().getLogicDelete())) {
            if (polishNotation == null || !polishNotation.containsField("delAt")) {
                if (polishNotation == null) {
                    polishNotation = new PolishNotation();
                }
                polishNotation.addToSelfAnd(new PolishNotation("(delAt eq '" + Tools.NOT_DEL_STR + "')", false));
            }
        }
        if (Boolean.TRUE.equals(model.gainModel().getTenantIsolated())) {
            var tntId = ThreadLocalTools.getTntId();
            if (tntId != null) {
                if (polishNotation == null) {
                    polishNotation = new PolishNotation();
                }
                polishNotation.addToSelfAnd(new PolishNotation("(tntId eq '" + tntId + "')"));
            }
        }
        return polishNotation;
    }

    @SuppressWarnings("unchecked")
    public static void checkWritePermission(Modddel<?> model, List<String> ids) {
        if (!DATA_RULE_ENABLED || Tools.isEmpty(ids)) {
            return;
        }
        var modelCode = model.gainModelCode();
        PolishNotation dataFilter = model.env(ModddelDataLineRule.class).getDataFilter(modelCode);
        if (dataFilter == null) {
            return;
        }
        var accessibleData = model.selectByIds(ids, ID);
        var accessibleKeys = accessibleData.stream()
                .map(Modddel::getId)
                .collect(Collectors.toSet());
        var inaccessibleKeys = ids.stream()
                .filter(id -> !accessibleKeys.contains(id))
                .collect(Collectors.toList());
        if (!inaccessibleKeys.isEmpty()) {
            log.warn("【写操作权限拦截】模型={}, 操作类型=更新/删除, 无权访问的ID={}",
                    modelCode, inaccessibleKeys);
            throw new OperationDisallowedException(
                    "您无权修改或删除以下数据（ID: " + inaccessibleKeys +
                            "），请检查数据权限配置或联系管理员"
            );
        }
    }

    @SuppressWarnings("unchecked")
    public static <T extends Modddel> List<T> applyPostFilter(Modddel<?> model, List<T> list) {
        if (!DATA_RULE_ENABLED || Tools.isEmpty(list)) {
            return list;
        }
        var modelCode = model.gainModelCode();
        PolishNotation dataFilter = model.env(ModddelDataLineRule.class).getDataFilter(modelCode);
        if (dataFilter == null || Tools.isEmpty(list)) {
            return list;
        }
        int originalSize = list.size();
        List<T> filteredList = list.stream()
                .filter(dataFilter::test)
                .collect(Collectors.toList());
        int filteredSize = filteredList.size();
        if (originalSize != filteredSize) {
            var filteredKeys = list.stream()
                    .filter(item -> !dataFilter.test(item))
                    .map(Modddel::getId)
                    .collect(Collectors.toList());
            log.warn("【数据规则拦截】模型={}, 共{}条数据，其中{}条因权限规则被拦截",
                    modelCode, originalSize, originalSize - filteredSize);
            log.debug("【被拦截的ID】{}", filteredKeys);
            throw new OperationDisallowedException(
                    "查询结果中有 " + (originalSize - filteredSize) +
                            " 条数据您无权访问（ID: " + filteredKeys +
                            "），请联系管理员确认数据权限配置"
            );
        }
        return filteredList;
    }
}
