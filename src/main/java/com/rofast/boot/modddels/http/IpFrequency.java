package com.rofast.boot.modddels.http;

import com.rofast.boot.common.anno.Comment;
import com.rofast.boot.common.anno.DomainEntity;
import com.rofast.boot.common.anno.Id;
import com.rofast.boot.common.anno.field.IntegerField;
import com.rofast.boot.core.redis.RedisStringModddel;
import com.rofast.boot.modddels.env.support.IdSource;
import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.tools.SpringUtils;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;

import java.text.SimpleDateFormat;
import java.util.Date;

@AllArgsConstructor
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Data
@DomainEntity( code = "modddel-ip-frequency", name = "IP频率记录")
public class IpFrequency extends RedisStringModddel<IpFrequency> {

    private static boolean IP_FREQUENCY_ENABLED = false;

    @Comment(" IP + 模型 + 方法 + 分钟")
    @Id(from = IdSource.EXTERNAL)
    protected String id;

    @IntegerField(name = "调用次数")
    private Integer count;

    @Override
    protected long redisExpire() {
        return 120L;
    }

    @Override
    public void runAfterRegister() {
        IP_FREQUENCY_ENABLED = "true".equalsIgnoreCase(SpringUtils.getProperty("modddels.ip-frequency.enabled"));
    }

    public void checkLegal(String ip, String modelCode, String method, int maxTimes) {
        if (!IP_FREQUENCY_ENABLED) {
            return;
        }
        var minute = new SimpleDateFormat("mm").format(new Date());
        var id = ip + ":" + modelCode + ":" + method + ":" + minute;
        var obj = selectById(id, null);
        if(obj == null) {
            obj = new IpFrequency();
            obj.setId(id);
            obj.setCount(0);
        }
        if(obj.getCount() >= maxTimes) {
            throw new BusinessException("调用次数达到最大次数限制");
        }
        obj.setCount(obj.getCount() + 1);
        save(obj);
    }


}
