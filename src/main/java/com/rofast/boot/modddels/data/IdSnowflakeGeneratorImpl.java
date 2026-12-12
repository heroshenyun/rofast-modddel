package com.rofast.boot.modddels.data;

import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import com.rofast.boot.common.exceptions.SystemException;
import com.rofast.boot.modddels.data.interfaze.IdSnowflakeGenerator;
import com.rofast.boot.repository.RedisClient;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.tools.Tools;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.AllArgsConstructor;
import lombok.extern.log4j.Log4j2;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

@Log4j2
@AllArgsConstructor
@EqualsAndHashCode(callSuper = true)
@Data
@ValueObject(code = "modddel-id-snowflake", name = "雪花ID生成器")
public class IdSnowflakeGeneratorImpl extends ValueObjectModddel<IdSnowflakeGeneratorImpl>
        implements IdSnowflakeGenerator {

    private static final long MACHINE_ID_BITS = 10L;
    private static final long SEQUENCE_BITS = 12L;
    private static final long MAX_MACHINE_ID = ~(-1L << MACHINE_ID_BITS);
    private static final long MAX_SEQUENCE = ~(-1L << SEQUENCE_BITS);
    private static final long MACHINE_ID_SHIFT = SEQUENCE_BITS;
    private static final long TIMESTAMP_SHIFT = SEQUENCE_BITS + MACHINE_ID_BITS;
    private static final long EPOCH = 1704067200000L;

    private static final String CONFIG_PREFIX = "modddels.snowflake.";
    private static final String REDIS_KEY_PREFIX = "modddel:snowflake:workerId:";

    private static final long DEFAULT_LOCK_EXPIRE_SECONDS = 30L;
    private static final long DEFAULT_RENEW_PERIOD_SECONDS = 10L;

    private static long WORKER_ID = -1;
    private static long sequence = 0L;
    private static long lastTimestamp = -1L;
    private static volatile boolean workerIdInitialized = false;
    private static Thread renewThread;

    private static String getConfig(String key) {
        String value = SpringUtils.getProperty(CONFIG_PREFIX + key);
        return (value != null && !value.trim().isEmpty()) ? value.trim() : null;
    }

    private static long getConfigLong(String key, long defaultValue) {
        return Tools.toLong(getConfig(key), defaultValue);
    }

    @Override
    public long getWorkerId() {
        if (!workerIdInitialized) {
            synchronized (IdSnowflakeGeneratorImpl.class) {
                if (!workerIdInitialized) {
                    String prop = getConfig("worker-id");
                    if (prop == null) {
                        throw new SystemException("未配置worker-id，请在配置文件中设置 modddels.snowflake.worker-id");
                    }
                    WORKER_ID = Long.parseLong(prop);
                    if (WORKER_ID < 0 || WORKER_ID > MAX_MACHINE_ID) {
                        throw new SystemException(
                                "worker-id超出范围，允许范围: 0 ~ " + MAX_MACHINE_ID + "，当前值: " + WORKER_ID
                        );
                    }
                    log.info("----------------------- 雪花ID生成器已加载 workerId={}，允许范围: 0~{}，请确保每个实例的workerId全局唯一 -------------------", WORKER_ID, MAX_MACHINE_ID);
                    workerIdInitialized = true;
                }
            }
        }
        return WORKER_ID;
    }

    @Override
    public boolean testAndKeep() {
        long mid = getWorkerId();
        long lockExpire = getConfigLong("lock-expire", DEFAULT_LOCK_EXPIRE_SECONDS);
        long renewPeriod = getConfigLong("renew-period", DEFAULT_RENEW_PERIOD_SECONDS);

        RedisClient redisClient;
        try {
            redisClient = SpringUtils.getBean(RedisClient.class);
            if(redisClient.getRedisTemplate() == null) {
               log.warn("redis不可用，跳过workerId抢占检查");
               return true;
            }
        } catch (Exception e) {
            log.warn("RedisClient 不可用，跳过workerId抢占");
            return true;
        }

        String redisKey = REDIS_KEY_PREFIX + mid;
        boolean acquired = redisClient.setIfAbsent(redisKey, mid + "", lockExpire);
        if (!acquired) {
            throw new SystemException(
                    "workerId " + mid + " 已被其他实例占用，请更换 modddels.snowflake.workerId 配置"
            );
        }

        if (renewThread == null || !renewThread.isAlive()) {
            renewThread = new Thread(() -> {
                while (true) {
                    try {
                        Thread.sleep(renewPeriod * 1000L);
                        redisClient.set(redisKey, mid + "", lockExpire);
                    } catch (InterruptedException e) {
                        log.info("workerId续期线程已停止, workerId: {}", mid);
                        break;
                    } catch (Exception e) {
                        log.error("workerId续期失败, workerId: {}", mid, e);
                    }
                }
            });
            renewThread.setDaemon(true);
            renewThread.setName("snowflake-workerId-renew-" + mid);
            renewThread.start();
        }
        return true;
    }

    @Override
    public String nextId(String modelCode) {
        return nextId();
    }

    @Override
    public String nextId() {
        synchronized (IdSnowflakeGeneratorImpl.class) {
            long timestamp = System.currentTimeMillis();
            if (timestamp < lastTimestamp) {
                throw new SystemException(
                        "时钟回拨，拒绝生成ID，回拨时间: " + (lastTimestamp - timestamp) + "ms"
                );
            }
            if (timestamp == lastTimestamp) {
                sequence = (sequence + 1) & MAX_SEQUENCE;
                if (sequence == 0) {
                    timestamp = waitNextMillis(lastTimestamp);
                }
            } else {
                sequence = 0L;
            }
            lastTimestamp = timestamp;
            long id = ((timestamp - EPOCH) << TIMESTAMP_SHIFT)
                    | (getWorkerId() << MACHINE_ID_SHIFT)
                    | sequence;
            return String.valueOf(id);
        }
    }

    private long waitNextMillis(long lastTimestamp) {
        long timestamp = System.currentTimeMillis();
        while (timestamp <= lastTimestamp) {
            timestamp = System.currentTimeMillis();
        }
        return timestamp;
    }

    @Override
    public void runAfterRegister() {
        var valid = testAndKeep();
        if(!valid) {
            log.error( "workerId("+ this.getWorkerId() +")抢占失败，程序将退出,请严格执行一个实例分配一个id的规则，否则会有ID重复风险！！！！！");
            System.exit(1);
        }
        log.info("----------------------- 雪花ID生成器注册完成，workerId={}，Redis分布式锁续期已启动 ----------------------", this.WORKER_ID);
        registerShutdownHook();
    }


    private void registerShutdownHook() {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            try {
                RedisClient redisClient = SpringUtils.getBean(RedisClient.class);
                String redisKey = REDIS_KEY_PREFIX + getWorkerId();
                redisClient.del(redisKey);
                log.info("workerId {} 的Redis锁已释放", getWorkerId());
            } catch (Exception e) {
                log.warn("释放workerId锁失败: {}", e.getMessage());
            }
        }, "snowflake-worker-id-shutdown"));
    }

    @Override
    public void parseId(String idStr) {
        var id = Long.parseLong(idStr);
        long sequence = id & ((1L << SEQUENCE_BITS) - 1);
        long workerId = (id >>> SEQUENCE_BITS) & ((1L << MACHINE_ID_BITS) - 1);
        long timestamp = (id >>> (SEQUENCE_BITS + MACHINE_ID_BITS)) + EPOCH;

        System.out.println("时间戳(ms): " + timestamp);
        System.out.println("时间: " + DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS")
                .withZone(ZoneId.systemDefault()).format(Instant.ofEpochMilli(timestamp)));
        System.out.println("workerId: " + workerId);
        System.out.println("序号: " + sequence);
    }
}
