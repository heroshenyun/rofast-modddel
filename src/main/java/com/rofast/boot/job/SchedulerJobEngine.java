package com.rofast.boot.job;

import com.rofast.boot.repository.RedisClient;
import lombok.extern.log4j.Log4j2;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

/**
 * 定时任务调度器。
 * 在 Bootstrap 中创建并启动，负责将所有 ScheduledJob 注册到调度线程池。
 */
@Log4j2
public class SchedulerJobEngine {

    private final ScheduledExecutorService executor = Executors.newSingleThreadScheduledExecutor(r -> {
        var t = new Thread(r, "modddel-job-scheduler");
        t.setDaemon(true);
        return t;
    });

    private final List<ScheduledJob> jobs = new ArrayList<>();

    private final RedisClient redisClient;

    public SchedulerJobEngine(RedisClient redisClient) {
        this.redisClient = redisClient;
    }

    public SchedulerJobEngine register(ScheduledJob job) {
        job.setRedisClient(redisClient);
        jobs.add(job);
        return this;
    }

    public void start() {
        if (jobs.isEmpty()) {
            return;
        }
        for (var job : jobs) {
            executor.scheduleAtFixedRate(
                    job::tryExecute,
                    job.getIntervalSeconds(),
                    job.getIntervalSeconds(),
                    TimeUnit.SECONDS
            );
            log.info("【定时任务】已注册: {}, 间隔: {}秒", job.getJobName(), job.getIntervalSeconds());
        }
    }

    public void shutdown() {
        executor.shutdown();
    }
}
