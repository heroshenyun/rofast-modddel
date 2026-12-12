package com.rofast.boot.modddels.data;

import com.rofast.boot.common.anno.Comment;
import com.rofast.boot.common.anno.DomainEntity;
import com.rofast.boot.common.anno.Id;
import com.rofast.boot.common.anno.WebInterface;
import com.rofast.boot.common.anno.field.ListStrField;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.common.result.Result;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.core.memory.DoubleLevelLocalModddel;
import com.rofast.boot.modddels.data.interfaze.DataColumnRuleLoader;
import com.rofast.boot.modddels.env.ModddelDefine;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.env.support.IdSource;
import com.rofast.boot.modddels.http.support.RequestMethod;
import com.rofast.boot.modddels.mq.interfaze.ModddelMq;
import com.rofast.boot.polish.PolishNotation;
import com.rofast.boot.polish.support.Polish;
import com.rofast.boot.repository.SqlDialectResolver;
import com.rofast.boot.tools.*;
import lombok.*;
import lombok.extern.log4j.Log4j2;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;

@Log4j2
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Data
@DomainEntity(code = "modddel-data-column-rule", name = "数据列权限规则", categoryKey = "lineRuleId")
public class ModddelDataColumnRule extends DoubleLevelLocalModddel<ModddelDataColumnRule> {

    private static boolean DATA_RULE_ENABLED = false;

    @Comment("规则'modelCode:roleId:code'")
    @Id(name = "规则ID", from = IdSource.EXTERNAL)
    private String id;

    @Comment("行规则ID，即modelCode:roleId")
    @StringField(name = "行规则ID", notEmpty = true)
    private String lineRuleId;

    @Comment("规则编码")
    @StringField(name = "规则编码", notEmpty = true)
    private String code;

    @Comment("匹配表达式，支持占位符${userId}/${now}等，用PolishNotation.test逐条匹配数据对象")
    @StringField(name = "匹配表达式", notEmpty = true)
    private String expr;

    @Comment("查询时禁止返回的字段列表")
    @ListStrField(name = "查询禁止字段")
    private List<String> queryForbidden;

    @Comment("匹配时允许编辑的字段列表（白名单），为空则取模型所有直接字段")
    @ListStrField(name = "允许编辑字段")
    private List<String> editAllowed;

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
            log.info("数据列权限规则已启用发布订阅同步模式");
        } else {
            log.error("数据列权限规则未找到MQ实现，无法跨实例同步，建议配置modddels.mq.mode=REDIS");
        }
    }

    /**
     * 广播通知所有在线实例重新加载数据列权限规则。
     */
    public void publish() {
        var mq = this.envImplOrNull(ModddelMq.class);
        if (mq != null) {
            mq.publish(gainModelCode() + ":reload", "reload");
        }
    }

    private static int WARNING_TIMES = 0;

    /**
     * 从远端加载列权限规则到本地内存。
     * 按 lineRuleId 分类清理旧数据后重新插入，确保与远端一致。
     */
    private void load() {
        try {
            var remoteList = envImpl(DataColumnRuleLoader.class).load();
            // 按 lineRuleId 分组，逐组清理并重新加载
            Map<String, List<ModddelDataColumnRule>> grouped = new HashMap<>();
            for (var rule : remoteList) {
                var cat = rule.getLineRuleId();
                if (Tools.isEmpty(cat)) {
                    continue;
                }
                grouped.computeIfAbsent(cat, k -> new ArrayList<>()).add(rule);
            }
            for (var entry : grouped.entrySet()) {
                var existing = this.withCategory(entry.getKey()).select(new PolishNotation("(1 eq 1)"));
                if (!existing.isEmpty()) {
                    this.delete(existing.stream().map(ModddelDataColumnRule::getId).toList());
                }
                this.insert(entry.getValue());
            }
        } catch (Exception e) {
            log.error("同步列权限规则报错", e);
            WARNING_TIMES++;
            if (WARNING_TIMES < 10) {
                log.info("没有配置列权限规则，建议配置列权限规则，并且实现DataColumnRuleLoader接口");
            }
        }
    }

    /**
     * 获取当前角色对指定模型的列权限规则列表。
     * 每条规则的 expr 已完成占位符替换并构建为 PolishNotation。
     *
     * @param modelCode 目标模型编码
     * @return 解析后的列权限规则列表，无配置时返回空列表
     */
    public List<ColumnRuleParsed> getColumnRules(String modelCode) {
        if (!DATA_RULE_ENABLED) {
            return List.of();
        }
        if ("modddel-data-column-rule".equals(modelCode)) {
            return List.of();
        }
        if (ThreadLocalTools.get(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE) != null) {
            return List.of();
        }
        var roleId = ThreadLocalTools.get(ThreadLocalTools.MODDDEL_ROLE_ID);
        if (Tools.isEmpty(roleId)) {
            return List.of();
        }
        var ruleId = modelCode + ":" + roleId;
        //直接拿repository，避免反复递归调用复杂
        var rules = this.gainMemoryRepository().selectByPolish(
                gainModel(), Polish.of("(lineRuleId eq '${}')", ruleId), Polish.all())
                .stream().map(t -> (ModddelDataColumnRule)t).toList();
        if (Tools.isEmpty(rules)) {
            return List.of();
        }
        var result = new ArrayList<ColumnRuleParsed>();
        for (var rule : rules) {
            var exprStr = rule.getExpr();
            if (Tools.isEmpty(exprStr)) {
                continue;
            }
            exprStr = replacePlaceholders(exprStr);
            var notation = new PolishNotation(exprStr);
            result.add(new ColumnRuleParsed(notation, rule.getQueryForbidden(), rule.getEditAllowed()));
        }
        return result;
    }

    /**
     * 从查询结果中按列权限规则静默移除匹配字段的值。
     * 逐条数据对象匹配列规则 expr，命中则将 queryForbidden 字段置 null。
     *
     * @param modelCode 目标模型编码
     * @param results   查询结果列表
     */
    @SuppressWarnings("unchecked")
    public void stripColumnFieldsFromResults(String modelCode, List<?> results) {
        if (!DATA_RULE_ENABLED || Tools.isEmpty(results)) {
            return;
        }
        if (ThreadLocalTools.get(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE) != null) {
            return;
        }
        var columnRules = this.getColumnRules(modelCode);
        if (Tools.isEmpty(columnRules)) {
            return;
        }
        var define = ModddelDefine.gainModel(modelCode);
        if (define == null) {
            return;
        }
        for (var result : results) {
            var modddel = (Modddel<?>) result;
            for (var rule : columnRules) {
                if (rule.notation().test(modddel) && !Tools.isEmpty(rule.queryForbidden())) {
                    for (var fieldKey : rule.queryForbidden()) {
                        var field = define.getFieldMap().get(fieldKey);
                        if (field != null) {
                            modddel.callSetter(field, null);
                        }
                    }
                }
            }
        }
    }

    /**
     * 从更新参数中按列权限规则静默裁剪字段。
     * 白名单机制：逐条匹配列规则 expr，收集所有匹配规则的 editAllowed 并集，
     * 不在并集中的字段值清空并从 _setNull 中排除。
     * 无规则匹配时不生效（全开放）。
     *
     * @param modelCode 目标模型编码
     * @param params    更新参数列表
     */
    public void stripColumnFieldsFromParams(String modelCode, List<? extends Modddel> params) {
        if (!DATA_RULE_ENABLED || Tools.isEmpty(params)) {
            return;
        }
        if (ThreadLocalTools.get(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE) != null) {
            return;
        }
        var columnRules = this.getColumnRules(modelCode);
        if (Tools.isEmpty(columnRules)) {
            return;
        }
        var define = ModddelDefine.gainModel(modelCode);
        if (define == null) {
            return;
        }
        for (var param : params) {
            // 收集当前参数匹配到的所有规则
            var matchedRules = new ArrayList<ColumnRuleParsed>();
            for (var rule : columnRules) {
                if (rule.notation().test(param)) {
                    matchedRules.add(rule);
                }
            }
            // 无规则匹配，不限制编辑
            if (matchedRules.isEmpty()) {
                continue;
            }
            // 合并所有匹配规则的 allowFields，取并集
            var allowFields = new HashSet<String>();
            for (var rule : matchedRules) {
                allowFields.addAll(gainAllowFields(modelCode, rule));
            }
            // 不在允许列表中的字段全部清空
            for (var fieldKey : define.getFieldMap().keySet()) {
                if (Modddel.ID.equals(fieldKey) || allowFields.contains(fieldKey)) {
                    continue;
                }
                var field = define.getFieldMap().get(fieldKey);
                if (field != null) {
                    param.callSetter(field, null);
                }
            }
            // _setNull 也只保留允许编辑的字段
            if (!Tools.isEmpty(param.get_setNull())) {
                param.get_setNull().retainAll(allowFields);
            }
        }
    }

    /**
     * 获取列权限规则允许编辑的字段集合。
     * 第一步：editAllowed 为空时取模型的所有直接字段（defaultFields），否则取 editAllowed。
     * 第二步：排除 queryForbidden 中的字段，防止盲写（不可见的字段也不可编辑）。
     *
     * @param modelCode 目标模型编码
     * @param rule      列权限规则
     * @return 允许编辑的字段名集合
     */
    public List<String> gainAllowFields(String modelCode, ColumnRuleParsed rule) {
        var define = ModddelDefine.gainModel(modelCode);
        if (define == null) {
            return List.of();
        }
        // 第一步：editAllowed 为空取模型默认字段，否则取 editAllowed
        List<String> base;
        if (Tools.isEmpty(rule.editAllowed())) {
            base = new ArrayList<>(define.getDefaultFields());
        } else {
            base = new ArrayList<>(rule.editAllowed());
        }
        // 第二步：排除 queryForbidden，防止盲写
        if (!Tools.isEmpty(rule.queryForbidden())) {
            base.removeAll(rule.queryForbidden());
        }
        return base;
    }

    /**
     * 替换 expr 中的占位符。
     * 支持 '${key}' 字符串类型（替换后自动加单引号）和 ${key} 数字类型（替换后不加引号）。
     * 内置占位符：{userId}、{now}，自定义占位符从 ThreadLocalTools 中查找。
     *
     * @param expr 原始表达式
     * @return 替换后的表达式
     */
    private String replacePlaceholders(String expr) {
        var pattern = java.util.regex.Pattern.compile("'?\\$\\{(\\w+)}'?");
        var matcher = pattern.matcher(expr);
        var sb = new StringBuilder();
        while (matcher.find()) {
            String fullMatch = matcher.group(0);
            String key = matcher.group(1);
            String value = resolvePlaceholder(key);

            boolean hasQuotes = fullMatch.startsWith("'");

            String replacement;
            if (value == null) {
                replacement = "null";
            } else if (hasQuotes) {
                replacement = "'" + escapeSql(value) + "'";
            } else {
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
     * @return 占位符值，找不到则返回 null
     */
    private String resolvePlaceholder(String key) {
        return switch (key) {
            case "userId" -> Tools.toString(ThreadLocalTools.getUserId());
            case "now" -> Tools.now();
            default -> Tools.toString(ThreadLocalTools.get(key));
        };
    }

    /**
     * 获取指定记录的可编辑字段列表，供前端渲染编辑规则。
     * 逻辑：按ID查全量数据 → 匹配列规则取 editAllowed 并集 → 排除行规则禁止字段。
     * 无规则匹配时返回模型所有直接字段（减去行规则禁止字段）。
     */
    @WebInterface(name = "获取可编辑字段列表", method = RequestMethod.GET,
            paramDesc = """
            [{"field":"modelCode","type":"string","name":"模型编码"},
            {"field":"id","type":"string","name":"记录ID"}]""",
            respDesc = "允许编辑的字段名列表")
    @SuppressWarnings("unchecked")
    public Result<ModddelDataColumnRule> gainEditAllow(Map<String, String> param) {
        var modelCode = param.get("modelCode");
        var id = param.get("id");
        if (Tools.isEmpty(modelCode) || Tools.isEmpty(id)) {
            return Result.okWithObj(null);
        }

        // 先获取列规则
        var columnRules = this.getColumnRules(modelCode);
        var define = ModddelDefine.gainModel(modelCode);
        // 跳过数据规则，防止递归和干扰匹配
        ThreadLocalTools.set(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE, "true");
        try {
            // 通过 modelCode 动态获取模型实例并查全量数据
            var record = env(modelCode).selectById(id, "*");
            if (record == null) {
                return Result.okWithObj(null);
            }
            if (define == null) {
                return Result.okWithObj(null);
            }
            // 获取列规则并匹配
            var allowFields = new HashSet<String>();
            if (Tools.isEmpty(columnRules)) {
                // 无列规则配置，所有直接字段可编辑
                allowFields.addAll(define.getDefaultFields());
            } else {
                //有配置以配置为准，一条都不匹配，则不可编辑，否则会造成匹配规则的数据比没有任何规则匹配的数据权限还小的问题
                for (var rule : columnRules) {
                    if (rule.notation().test(record)) {
                        allowFields.addAll(this.gainAllowFields(modelCode, rule));
                    }
                }
            }
            // 排除行规则的禁止字段（不可见的字段也不可编辑）
            var forbiddenFields = env(ModddelDataLineRule.class).getForbiddenFields(modelCode);
            if (!Tools.isEmpty(forbiddenFields)) {
                forbiddenFields.forEach(allowFields::remove);
            }
            for(var auditField : List.of("crtId", "crtBy","crtAt","updId","updBy","updAt","delAt","tntId","id")) {
                allowFields.remove(auditField);
            }
            var res = new ModddelDataColumnRule();
            res.setEditAllowed(new ArrayList<>(allowFields));
            return Result.okWithObj(res);
        } finally {
            ThreadLocalTools.remove(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE);
        }
    }

    /**
     * 列权限规则解析结果。
     * 持有已替换占位符的 PolishNotation 和查询禁止/编辑允许字段列表。
     *
     * @param notation       已解析的波兰表达式
     * @param queryForbidden  查询禁止字段（黑名单）
     * @param editAllowed     允许编辑字段（白名单）
     */
    public record ColumnRuleParsed(
            PolishNotation notation,
            List<String> queryForbidden,
            List<String> editAllowed
    ) {}
}
