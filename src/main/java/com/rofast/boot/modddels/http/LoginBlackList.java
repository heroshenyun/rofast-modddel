package com.rofast.boot.modddels.http;

import com.rofast.boot.common.anno.Comment;
import com.rofast.boot.common.anno.DomainEntity;
import com.rofast.boot.common.anno.Id;
import com.rofast.boot.core.memory.SingleLevelLocalModddel;
import com.rofast.boot.common.anno.field.LongField;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.modddels.env.support.IdSource;
import com.rofast.boot.modddels.http.interfaze.BlackListLoader;
import com.rofast.boot.modddels.mq.interfaze.ModddelMq;
import com.rofast.boot.polish.support.Polish;
import com.rofast.boot.modddels.http.support.BlackListType;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.tools.Tools;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.extern.log4j.Log4j2;


@Log4j2
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Data
@DomainEntity( code = "modddel-black-list", name = "登录黑名单")
public class LoginBlackList extends SingleLevelLocalModddel<LoginBlackList> {

    @Comment("userType:userID")
    @Id(name = "用户类型:用户ID", from = IdSource.EXTERNAL)
    protected String id;

    private static boolean BLACK_LIST_ENABLED = false;

    @StringField(name = "限制类型", selection = BlackListType.class)
    private String type;

    @LongField(name = "过期时间")
    private Long expireAt;

    public LoginBlackList(String id, String type, Long expireAt) {
        this.id = id;
        this.type = type;
        this.expireAt = expireAt;
    }


    @Override
    public void runAfterRegister() {
        BLACK_LIST_ENABLED = "true".equalsIgnoreCase(SpringUtils.getProperty("modddels.black-list.enabled"));
        if (!BLACK_LIST_ENABLED) {
            return;
        }
        this.load();
        var mq = this.envImplOrNull(ModddelMq.class);
        if (mq != null) {
            mq.subscribe(gainModelCode() + ":reload", msg -> this.load());
            log.info("黑名单已启用发布订阅同步模式");
        } else {
            log.error("黑名单未找到MQ实现，无法跨实例同步，建议配置modddels.mq.mode=REDIS");
        }
    }

    /**
     * 广播通知所有在线实例重新加载黑名单数据。
     * 修改黑名单数据后应调用此方法，确保多实例数据一致。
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
            var remoteList = envImpl(BlackListLoader.class).load();
            //无论是否加载到，先删掉现在的，
            var localList = this.select(Polish.of("(id is_not null)"));
            if(!localList.isEmpty()) {
                this.delete(localList.stream().map(LoginBlackList::getId).toList());
            }

            //设置远端的
            if(!remoteList.isEmpty()) {
                this.insert(remoteList);
            }
        } catch (Exception e) {
            WARNING_TIMES ++;
            if(WARNING_TIMES < 10) {
                log.info("没有配置黑名单，建议配置黑名单来源，并且实现 BlackListLoader接口");
            }

        }


    }

    public boolean judge(String userType, String id, Long expireAt) {
        if (!BLACK_LIST_ENABLED) {
            return true;
        }
        var black = this.selectById(userType + ":" + id, null);
        if(black == null ) {
            //匹配不到，合法
            return true;
        }
        if(Tools.eq(black.getType(), BlackListType.ALL)) {
            //匹配到了，全部封禁模式，不合法
            return false;
        }
        //剩下的是对比模式
        if(black.getExpireAt() == null) {
            //第一次拿到过期时间，设置并且同步本地（内存）和远程（磁盘）
            black.setExpireAt(expireAt);
            this.update(black);
            envImpl(BlackListLoader.class).syncExpireAt(black);
            //抓到了，不合法
            return false;
        } else {
            //新生成的token是合法的
            return expireAt > black.getExpireAt();
        }


    }
}
