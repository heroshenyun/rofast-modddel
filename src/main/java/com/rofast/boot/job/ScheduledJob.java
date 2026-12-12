package com.rofast.boot.job;

import com.rofast.boot.repository.RedisClient;
import lombok.Getter;
import lombok.extern.log4j.Log4j2;

/**
 * 定时任务抽象基类。
 * 继承此类并实现 {@link #doJob()} 即可定义一个定时任务。
 * 多实例环境下通过 Redis 分布式锁保证同一时刻只有一个实例执行。
 */
@Log4j2
public abstract class ScheduledJob {

    @Getter
    private final String jobName;

    @Getter
    private final long intervalSeconds;

    protected ScheduledJob(String jobName, long intervalSeconds) {
        this.jobName = jobName;
        this.intervalSeconds = intervalSeconds;
    }

    /**
     * 任务逻辑，子类实现。
     */
    protected abstract void doJob();

    /**
     * 由 JobScheduler 注入，不要手动调用。
     */
    @Getter
    private RedisClient redisClient;

    public void setRedisClient(RedisClient redisClient) {
        this.redisClient = redisClient;
    }

    /**
     * 内部方法：尝试获取分布式锁，成功则执行任务。
     */
    public final void tryExecute() {
        String lockKey = "modddel:job:lock:" + jobName;
        boolean locked = redisClient.setIfAbsent(lockKey, "1", intervalSeconds);
        if (!locked) {
            log.debug("【定时任务】{} 被其他实例抢占，跳过", jobName);
            return;
        }
        try {
            log.info("【定时任务】{} 开始执行", jobName);
            doJob();
            log.info("【定时任务】{} 执行完毕", jobName);
        } catch (Exception e) {
            log.error("【定时任务】{} 执行异常", jobName, e);
        }
    }
}
