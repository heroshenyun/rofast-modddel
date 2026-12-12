package com.rofast.boot.modddels.mq;

import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.modddels.mq.interfaze.ModddelMq;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.tools.Tools;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.extern.log4j.Log4j2;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.function.Consumer;

/**
 * 内存模式的消息队列实现。
 * 同时承担 NONE 模式（所有操作空跑）和 SINGLE_INSTANCE 模式（内存队列）。
 * <p>
 * 注意：SINGLE_INSTANCE 模式下，广播（publish/subscribe）仅在当前 JVM 内有效，
 * 多实例部署时无法跨实例广播，如需跨实例请使用 REDIS 模式。
 */
@Log4j2
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ValueObject(code = "modddel-mq-memory", name = "内存消息队列")
public class MqMemoryImpl extends ValueObjectModddel<MqMemoryImpl> implements ModddelMq {

    private static final Map<String, BlockingQueue<String>> queueMap = new ConcurrentHashMap<>();
    private static final Map<String, List<Consumer<String>>> subscriberMap = new ConcurrentHashMap<>();
    private static final Map<String, Thread> pollingThreads = new ConcurrentHashMap<>();
    private static final Set<String> lockedTopics = ConcurrentHashMap.newKeySet();

    private String topic;
    private String msg;

    private static boolean isNoneMode() {
        return ModddelMq.MODE_NONE.equalsIgnoreCase(SpringUtils.getProperty("modddels.mq.mode"));
    }

    private void checkLock(String topic) {
        if (lockedTopics.contains(topic)) {
            throw new BusinessException("topic[" + topic + "]已锁定，不允许此操作");
        }
    }

    // =================== 点对点 ===================

    @Override
    public void push(String topic, String msg) {
        if (isNoneMode()) return;
        this.topic = topic;
        this.msg = msg;
        log.info("队列:{} , 推入消息: {}", topic, msg);
        queueMap.computeIfAbsent(topic, k -> new LinkedBlockingQueue<>()).add(msg);
    }

    @Override
    public String consume(String topic) {
        if (isNoneMode()) return null;
        checkLock(topic);
        this.topic = topic;
        var queue = queueMap.get(topic);
        if (queue == null) return null;
        String msg = queue.poll();
        this.msg = msg;
        if (msg != null) {
            log.info("队列:{} , 消费消息: {}", topic, msg);
        }
        return msg;
    }

    @Override
    public void consume(String topic, Consumer<String> consumer) {
        if (isNoneMode()) return;
        checkLock(topic);
        this.topic = topic;
        if (pollingThreads.containsKey(topic)) {
            throw new BusinessException("topic[" + topic + "]已有消费在运行，请勿重复订阅");
        }
        long pollTimeout = Tools.toLong(SpringUtils.getProperty("modddels.mq.block-timeout"), 30L);
        Thread poller = new Thread(() -> {
            log.info("队列:{} , 阻塞消费已启动 (pollTimeout:{}s)", topic, pollTimeout);
            while (!Thread.currentThread().isInterrupted() && !lockedTopics.contains(topic)) {
                try {
                    var queue = queueMap.get(topic);
                    String msg = (queue != null) ? queue.poll(pollTimeout, TimeUnit.SECONDS) : null;
                    if (msg != null) {
                        log.info("队列:{} , 消费消息: {}", topic, msg);
                        try {
                            consumer.accept(msg);
                        } catch (Exception e) {
                            log.error("队列:{} , 消费回调出错", topic, e);
                        }
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    log.error("队列:{} , 阻塞消费异常", topic, e);
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
            pollingThreads.remove(topic);
            log.info("队列:{} , 阻塞消费已停止", topic);
        }, "mq-mem-block-" + topic);
        poller.setDaemon(true);
        pollingThreads.put(topic, poller);
        poller.start();
    }

    @Override
    public void cancelConsume(String topic) {
        if (isNoneMode()) return;
        lockedTopics.add(topic);
        log.info("队列:{} , 已取消消费（已锁定）", topic);
    }

    @Override
    public void cancelConsumeSubscribe(String topic) {
        if (isNoneMode()) return;
        Thread poller = pollingThreads.remove(topic);
        if (poller != null) {
            poller.interrupt();
            log.info("队列:{} , 轮询消费已取消", topic);
        }
    }

    // =================== 广播 ===================

    @Override
    public void publish(String topic, String msg) {
        if (isNoneMode()) return;
        this.topic = topic;
        this.msg = msg;
        var subscribers = subscriberMap.get(topic);
        if (subscribers == null || subscribers.isEmpty()) return;
        log.info("频道:{} , 广播消息: {} , 订阅者数: {}", topic, msg, subscribers.size());
        for (var subscriber : subscribers) {
            try {
                subscriber.accept(msg);
            } catch (Exception e) {
                log.error("频道:{} , 广播给某订阅者时出错", topic, e);
            }
        }
    }

    @Override
    public void subscribe(String topic, Consumer<String> consumer) {
        if (isNoneMode()) return;
        checkLock(topic);
        log.warn("内存模式的发布订阅仅在单实例内有效，多实例部署请使用{}模式。topic: {}", ModddelMq.MODE_REDIS, topic);
        this.topic = topic;
        subscriberMap.computeIfAbsent(topic, k -> new CopyOnWriteArrayList<>()).add(consumer);
    }

    @Override
    public void cancelSubscribe(String topic, Consumer<String> consumer) {
        if (isNoneMode()) return;
        var subscribers = subscriberMap.get(topic);
        if (subscribers != null) {
            subscribers.remove(consumer);
            log.info("频道:{} , 已取消一个订阅", topic);
        }
    }

    // =================== 锁定控制 ===================

    @Override
    public void lock(String topic) {
        lockedTopics.add(topic);
        cancelConsumeSubscribe(topic);
        log.info("topic:{} 已锁定", topic);
    }

    @Override
    public void unlock(String topic) {
        lockedTopics.remove(topic);
        log.info("topic:{} 已解锁", topic);
    }
}
