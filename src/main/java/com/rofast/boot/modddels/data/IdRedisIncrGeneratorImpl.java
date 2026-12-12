package com.rofast.boot.modddels.data;


import com.rofast.boot.common.anno.Tenant;
import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.modddels.data.interfaze.IdRedisIncrGenerator;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.repository.RedisClient;
import com.rofast.boot.tools.Tools;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.extern.log4j.Log4j2;

@Log4j2
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Data
@Tenant(false)
@ValueObject(code = "modddel-id-redis-incr", name = "Redis自增ID生成器")
public class IdRedisIncrGeneratorImpl extends ValueObjectModddel<IdRedisIncrGeneratorImpl>
        implements IdRedisIncrGenerator {

    private static final String REDIS_KEY_PREFIX = "modddel:id_incr:";

    @Override
    public String nextId(Class<? extends Modddel> clazz) {
        return nextId(ModddelEnvironment.getModelCode(clazz));
    }

    @Override
    public String nextId(String modelCode) {
        var define = ModddelEnvironment.gainModel(modelCode);
        String redisKey = REDIS_KEY_PREFIX + modelCode;
        RedisClient redisClient = this.gainRedisClient();

        Object curValue = redisClient.get(redisKey);
        if (curValue == null) {
            Modddel<?> model = this.env(define.getModelCode());
            String maxId = model.loadMaxId();
            long seedValue = maxId == null ? 1L : Long.parseLong(maxId.trim()) + 1;
            boolean initialized = redisClient.setIfAbsent(redisKey, seedValue + "");
            if (!initialized) {
                seedValue = redisClient.incr(redisKey, 1);
            }
            return formatId(define, seedValue);
        }

        Long newValue = redisClient.incr(redisKey, 1);
        return formatId(define, newValue);
    }

    private String formatId(IReadOnlyDefine define, long value) {
        Integer padLength = define.getIdPadLength();
        String numStr = (padLength != null && padLength > 0)
                ? String.format("%0" + padLength + "d", value)
                : String.valueOf(value);
        if (Boolean.TRUE.equals(define.getIdKeepPrefix())) {
            String prefix = Tools.isEmpty(define.getIdPrefix()) ? define.getModelCode() : define.getIdPrefix();
            return prefix + numStr;
        }
        return numStr;
    }
}
