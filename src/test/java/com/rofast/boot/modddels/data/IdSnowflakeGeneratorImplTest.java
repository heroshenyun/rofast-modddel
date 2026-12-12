package com.rofast.boot.modddels.data;

import com.rofast.boot.common.exceptions.SystemException;
import com.rofast.boot.test.ModddelTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 雪花ID生成器特征测试：workerId 配置校验、位布局、时钟回拨拒绝、
 * 序列回绕等待下一毫秒、并发唯一性。静态状态每测试重置。
 */
class IdSnowflakeGeneratorImplTest extends ModddelTestSupport {

    private static final long EPOCH = 1704067200000L;

    private final IdSnowflakeGeneratorImpl generator = new IdSnowflakeGeneratorImpl();

    @BeforeEach
    void setUp() {
        resetSnowflakeState();
    }

    @AfterEach
    void tearDown() {
        resetSnowflakeState();
        destroySpringContext();
    }

    private void resetSnowflakeState() {
        resetStaticField("com.rofast.boot.modddels.data.IdSnowflakeGeneratorImpl", "WORKER_ID", -1L);
        resetStaticField("com.rofast.boot.modddels.data.IdSnowflakeGeneratorImpl", "sequence", 0L);
        resetStaticField("com.rofast.boot.modddels.data.IdSnowflakeGeneratorImpl", "lastTimestamp", -1L);
        resetStaticField("com.rofast.boot.modddels.data.IdSnowflakeGeneratorImpl", "workerIdInitialized", false);
        resetStaticField("com.rofast.boot.modddels.data.IdSnowflakeGeneratorImpl", "renewThread", null);
    }

    private void initWithWorkerId(String workerId) {
        initEmptySpringContext(Map.of("modddels.snowflake.worker-id", workerId));
    }

    // ==================== workerId 配置 ====================

    @Test
    void getWorkerId_unconfigured_throws() {
        initEmptySpringContext();
        var ex = assertThrows(SystemException.class, generator::getWorkerId);
        assertTrue(ex.getMessage().contains("worker-id"));
    }

    @Test
    void getWorkerId_configured_returnsValue() {
        initWithWorkerId("5");
        assertEquals(5L, generator.getWorkerId());
    }

    @Test
    void getWorkerId_outOfRange_throws() {
        initWithWorkerId("1024");
        assertThrows(SystemException.class, generator::getWorkerId);
    }

    @Test
    void getWorkerId_negative_throws() {
        initWithWorkerId("-1");
        assertThrows(SystemException.class, generator::getWorkerId);
    }

    @Test
    void getWorkerId_maxBoundary_ok() {
        initWithWorkerId("1023");
        assertEquals(1023L, generator.getWorkerId());
    }

    // ==================== 位布局与单调性 ====================

    @Test
    void nextId_bitLayout_workerIdAndTimestamp() {
        initWithWorkerId("5");
        long before = System.currentTimeMillis();
        long id = Long.parseLong(generator.nextId());
        long after = System.currentTimeMillis();

        long sequence = id & 4095L;
        long workerId = (id >>> 12) & 1023L;
        long timestamp = (id >>> 22) + EPOCH;
        assertEquals(5L, workerId);
        assertEquals(0L, sequence);
        assertTrue(timestamp >= before && timestamp <= after);
    }

    @Test
    void nextId_sequential_strictlyIncreasing() {
        initWithWorkerId("1");
        long prev = -1;
        for (int i = 0; i < 1000; i++) {
            long id = Long.parseLong(generator.nextId());
            assertTrue(id > prev, "第" + i + "个ID未递增");
            prev = id;
        }
    }

    @Test
    void nextId_modelCodeOverload_sameBehavior() {
        initWithWorkerId("1");
        assertNotNull(generator.nextId("any-model"));
    }

    // ==================== 时钟回拨与序列回绕 ====================

    @Test
    void nextId_clockBackward_throws() {
        initWithWorkerId("1");
        resetStaticField("com.rofast.boot.modddels.data.IdSnowflakeGeneratorImpl",
                "lastTimestamp", System.currentTimeMillis() + 60_000L);
        var ex = assertThrows(SystemException.class, generator::nextId);
        assertTrue(ex.getMessage().contains("时钟回拨"));
    }

    @Test
    void nextId_sequenceRollover_resetsToZero() {
        initWithWorkerId("1");
        // 预置：当前毫秒已用到最大序列，下一次必然回绕（等待下一毫秒或自然进入新毫秒）
        resetStaticField("com.rofast.boot.modddels.data.IdSnowflakeGeneratorImpl",
                "lastTimestamp", System.currentTimeMillis());
        resetStaticField("com.rofast.boot.modddels.data.IdSnowflakeGeneratorImpl", "sequence", 4095L);
        long id = Long.parseLong(generator.nextId());
        assertEquals(0L, id & 4095L);
    }

    // ==================== 并发唯一性 ====================

    @Test
    void nextId_concurrent_allUnique() throws Exception {
        initWithWorkerId("7");
        int threads = 4;
        int perThread = 500;
        Set<String> ids = ConcurrentHashMap.newKeySet();
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch latch = new CountDownLatch(threads);
        for (int t = 0; t < threads; t++) {
            pool.submit(() -> {
                try {
                    for (int i = 0; i < perThread; i++) {
                        ids.add(generator.nextId());
                    }
                } finally {
                    latch.countDown();
                }
            });
        }
        assertTrue(latch.await(30, TimeUnit.SECONDS));
        pool.shutdown();
        assertEquals(threads * perThread, ids.size());
    }

    // ==================== testAndKeep 降级 ====================

    @Test
    void testAndKeep_redisUnavailable_returnsTrue() {
        initWithWorkerId("3");
        // 空代理上下文取不到 RedisClient，抢占检查降级放行
        assertTrue(generator.testAndKeep());
    }
}