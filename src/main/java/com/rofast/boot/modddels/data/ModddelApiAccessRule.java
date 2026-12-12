package com.rofast.boot.modddels.data;

import com.rofast.boot.common.anno.Comment;
import com.rofast.boot.common.anno.DomainEntity;
import com.rofast.boot.common.anno.Id;
import com.rofast.boot.common.anno.field.BooleanField;
import com.rofast.boot.common.anno.field.ListStrField;
import com.rofast.boot.common.exceptions.OperationDisallowedException;
import com.rofast.boot.core.memory.SingleLevelLocalModddel;
import com.rofast.boot.modddels.data.interfaze.DataAccessRuleLoader;
import com.rofast.boot.modddels.env.support.IdSource;
import com.rofast.boot.modddels.http.support.RequestMethod;
import com.rofast.boot.modddels.mq.interfaze.ModddelMq;
import com.rofast.boot.polish.support.Polish;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.tools.ThreadLocalTools;
import com.rofast.boot.tools.Tools;
import lombok.*;
import lombok.extern.log4j.Log4j2;

import java.util.List;

@Log4j2
@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Data
@DomainEntity(code = "modddel-api-access-rule", name = "接口访问权限规则")
public class ModddelApiAccessRule extends SingleLevelLocalModddel<ModddelApiAccessRule> {

    private static boolean DATA_RULE_ENABLED = false;
    private static boolean STRICT_MODE = false;

    @Comment("规则'modelCode:roleId'")
    @Id(name = "规则ID", from = IdSource.EXTERNAL)
    protected String id;

    @BooleanField(name = "是否允许读")
    private Boolean permGet = true;

    @BooleanField(name = "是否允许新增")
    private Boolean permPost = false;

    @BooleanField(name = "是否允许修改")
    private Boolean permPut = false;

    @BooleanField(name = "是否允许删除")
    private Boolean permDelete = false;

    @BooleanField(name = "是否允许SSE")
    private Boolean permSse = false;

    @BooleanField(name = "是否允许WS")
    private Boolean permWs = false;

    @ListStrField(name = "禁止调用的webApi")
    private List<String> forbiddenWebApi;

    @Override
    public void runAfterRegister() {
        DATA_RULE_ENABLED = "true".equalsIgnoreCase(SpringUtils.getProperty("modddels.data-rule.enabled"));
        STRICT_MODE = "true".equalsIgnoreCase(SpringUtils.getProperty("modddels.data-rule.strict-mode"));
        if (!DATA_RULE_ENABLED) {
            return;
        }
        this.load();
        var mq = this.envImplOrNull(ModddelMq.class);
        if (mq != null) {
            mq.subscribe(gainModelCode() + ":reload", msg -> this.load());
            log.info("接口访问权限规则已启用发布订阅同步模式");
        } else {
            log.error("接口访问权限规则未找到MQ实现，无法跨实例同步，建议配置modddels.mq.mode=REDIS");
        }
    }

    /**
     * 广播通知所有在线实例重新加载接口访问权限规则。
     * 修改规则后应调用此方法，确保多实例数据一致。
     */
    public void publish() {
        var mq = this.envImplOrNull(ModddelMq.class);
        if (mq != null) {
            mq.publish(gainModelCode() + ":reload", "reload");
        }
    }

    private static int WARNING_TIMES = 0;

    /**
     * 从远端加载接口访问权限规则到本地内存。
     * 先清理本地全部旧数据再插入远端数据，确保与远端一致。
     */
    private void load() {
        try {
            var remoteList = envImpl(DataAccessRuleLoader.class).load();
            //无论是否加载到，先删掉现在的
            var localList = this.select(Polish.of("(id is_not null)"));
            if (!localList.isEmpty()) {
                this.delete(localList.stream().map(ModddelApiAccessRule::getId).toList());
            }
            //设置远端的
            if (!remoteList.isEmpty()) {
                this.insert(remoteList);
            }
        } catch (Exception e) {
            log.error("同步接口访问权限规则报错", e);
            WARNING_TIMES++;
            if (WARNING_TIMES < 10) {
                log.info("没有配置接口访问权限规则，建议配置访问权限，并且实现DataAccessRuleLoader接口");
            }
        }
    }

    /**
     * 校验当前角色对指定模型的某类请求是否允许访问（不校验具体接口）。
     *
     * @param modelCode     模型编码
     * @param requestMethod 请求类型
     */
    public void checkAccess(String modelCode, RequestMethod requestMethod) {
        checkAccess(modelCode, requestMethod, null);
    }

    /**
     * 校验当前角色对指定模型的某类请求、某个具体接口是否允许访问。
     * 第一道门：按请求类型（GET/PUT/POST/DELETE/SSE/WS）校验 permXxx 开关；
     * 第二道门：按具体接口名校验 forbiddenWebApi 黑名单，命中则拒绝。
     *
     * @param modelCode     模型编码
     * @param requestMethod 请求类型
     * @param apiName       具体接口名（kebab风格，如 gain-edit-allow），传 null 表示不做接口级校验
     */
    public void checkAccess(String modelCode, RequestMethod requestMethod, String apiName) {
        if (!DATA_RULE_ENABLED) {
            return;
        }
        if ("true".equals(ThreadLocalTools.get(ThreadLocalTools.MODDDEL_SKIP_DATA_RULE))) {
            return;
        }
        var roleId = ThreadLocalTools.get(ThreadLocalTools.MODDDEL_ROLE_ID);
        if (Tools.isEmpty(roleId)) {
            if (STRICT_MODE) {
                throw new OperationDisallowedException(
                    "权限校验未通过：当前请求未携带用户/角色标识，拒绝操作");
            }
            return;
        }
        var id = modelCode + ":" + roleId;
        var accessRule = this.selectById(id, "permGet,permPost,permPut,permDelete,permSse,permWs,forbiddenWebApi");
        if (accessRule == null) {
            //没找到配置，默认通过
            return;
        }
        var allow = switch (requestMethod) {
            case POST -> accessRule.getPermPost();
            case DELETE -> accessRule.getPermDelete();
            case PUT -> accessRule.getPermPut();
            case GET -> accessRule.getPermGet();
            case SSE -> accessRule.getPermSse();
            case WS -> accessRule.getPermWs();
        };
        if (!allow) {
            throw new RuntimeException("依据配置" + roleId + "角色无法" + requestMethod + "操作");
        }
        //接口级黑名单：permXxx 放行后，再精确校验该具体接口是否被禁止
        if (!Tools.isEmpty(apiName)
                && !Tools.isEmpty(accessRule.getForbiddenWebApi())
                && accessRule.getForbiddenWebApi().contains(apiName)) {
            throw new OperationDisallowedException("依据配置" + roleId + "角色无法调用接口：" + apiName);
        }
    }
}
