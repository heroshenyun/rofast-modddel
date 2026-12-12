package com.rofast.boot.modddels.mq;

import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.core.valueobject.ValueObjectModddel;
import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.modddels.mq.interfaze.ModddelMq;
import com.rofast.boot.repository.RedisClient;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.tools.Tools;
import lombok.Data;
import lombok.EqualsAndHashCode;
import lombok.NoArgsConstructor;
import lombok.extern.log4j.Log4j2;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.listener.ChannelTopic;
import org.springframework.data.redis.listener.RedisMessageListenerContainer;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ThreadLocalRandom;
import java.util.function.Consumer;

@Log4j2
@Data
@NoArgsConstructor
@EqualsAndHashCode(callSuper = true)
@ValueObject(code = "modddel-mq-redis", name = "Redis消息队列")
public class MqRedisImpl extends ValueObjectModddel<MqRedisImpl> implements ModddelMq {

    private static final String KEY_PREFIX = "modddel:mq:";

    private static RedisClient redisClient;
    private static RedisMessageListenerContainer listenerContainer;

    private static final Map<String, List<Consumer<String>>> subscriberMap = new ConcurrentHashMap<>();
    private static final Map<String, Map<Consumer<String>, MessageListener>> listenerRegistry = new ConcurrentHashMap<>();
    private static final Map<String, Thread> pollingThreads = new ConcurrentHashMap<>();
    private static final Set<String> lockedTopics = ConcurrentHashMap.newKeySet();

    private String topic;
    private String msg;

    @Override
    public void runAfterRegister() {
        redisClient = SpringUtils.getBean(RedisClient.class);
        var factory = redisClient.getRedisTemplate().getRequiredConnectionFactory();
        listenerContainer = new RedisMessageListenerContainer();
        listenerContainer.setConnectionFactory(factory);
        listenerContainer.afterPropertiesSet();
        listenerContainer.start();
        log.info("Redis消息队列已初始化");
    }

    private void checkLock(String topic) {
        if (lockedTopics.contains(topic)) {
            throw new BusinessException("topic[" + topic + "]已锁定，不允许此操作");
        }
    }

    // =================== 点对点 ===================

    @Override
    public void push(String topic, String msg) {
        this.topic = topic;
        this.msg = msg;
        log.info("Redis队列:{} , 推入消息: {}", topic, msg);
        redisClient.lSet(KEY_PREFIX + topic, msg, true);
    }

    @Override
    public String consume(String topic) {
        checkLock(topic);
        this.topic = topic;
        Object result = redisClient.pop(KEY_PREFIX + topic, false);
        String msg = result != null ? result.toString() : null;
        this.msg = msg;
        if (msg != null) {
            log.info("Redis队列:{} , 消费消息: {}", topic, msg);
        }
        return msg;
    }

    @Override
    public void consume(String topic, Consumer<String> consumer) {
        checkLock(topic);
        this.topic = topic;
        if (pollingThreads.containsKey(topic)) {
            throw new BusinessException("topic[" + topic + "]已有消费在运行，请勿重复订阅");
        }
        long blockTimeout = Tools.toLong(SpringUtils.getProperty("modddels.mq.block-timeout"), 30L);
        Thread poller = new Thread(() -> {
            log.info("Redis队列:{} , 阻塞消费已启动 (blockTimeout:{}s)", topic, blockTimeout);
            while (!Thread.currentThread().isInterrupted() && !lockedTopics.contains(topic)) {
                try {
                    Object result = redisClient.blpop(KEY_PREFIX + topic, blockTimeout);
                    if (result != null) {
                        String msg = result.toString();
                        log.info("Redis队列:{} , 消费消息: {}", topic, msg);
                        try {
                            consumer.accept(msg);
                        } catch (Exception e) {
                            log.error("Redis队列:{} , 消费回调出错", topic, e);
                        }
                    } else {
                        Thread.sleep(ThreadLocalRandom.current().nextLong(500));
                    }
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                } catch (Exception e) {
                    log.error("Redis队列:{} , 阻塞消费异常", topic, e);
                    try {
                        Thread.sleep(1000);
                    } catch (InterruptedException ie) {
                        Thread.currentThread().interrupt();
                        break;
                    }
                }
            }
            pollingThreads.remove(topic);
            log.info("Redis队列:{} , 阻塞消费已停止", topic);
        }, "mq-redis-block-" + topic);
        poller.setDaemon(true);
        pollingThreads.put(topic, poller);
        poller.start();
    }

    @Override
    public void cancelConsume(String topic) {
        lockedTopics.add(topic);
        log.info("Redis队列:{} , 已取消消费（已锁定）", topic);
    }

    @Override
    public void cancelConsumeSubscribe(String topic) {
        Thread poller = pollingThreads.remove(topic);
        if (poller != null) {
            poller.interrupt();
            log.info("Redis队列:{} , 轮询消费已取消", topic);
        }
    }

    // =================== 广播 ===================

    @Override
    public void publish(String topic, String msg) {
        this.topic = topic;
        this.msg = msg;
        log.info("Redis频道:{} , 广播消息: {}", topic, msg);
        redisClient.getRedisTemplate().convertAndSend(topic, msg);
    }

    @Override
    public void subscribe(String topic, Consumer<String> consumer) {
        checkLock(topic);
        this.topic = topic;

        MessageListener listener = (message, pattern) -> {
            String body = new String(message.getBody());
            log.info("Redis频道:{} , 收到广播: {}", topic, body);
            try {
                consumer.accept(body);
            } catch (Exception e) {
                log.error("Redis频道:{} , 处理广播消息出错", topic, e);
            }
        };

        listenerContainer.addMessageListener(listener, new ChannelTopic(topic));
        subscriberMap.computeIfAbsent(topic, k -> new CopyOnWriteArrayList<>()).add(consumer);
        listenerRegistry.computeIfAbsent(topic, k -> new ConcurrentHashMap<>()).put(consumer, listener);
        log.info("Redis频道:{} , 已注册一个订阅", topic);
    }

    @Override
    public void cancelSubscribe(String topic, Consumer<String> consumer) {
        var listeners = listenerRegistry.get(topic);
        if (listeners != null) {
            MessageListener listener = listeners.remove(consumer);
            if (listener != null) {
                listenerContainer.removeMessageListener(listener, new ChannelTopic(topic));
                log.info("Redis频道:{} , 已取消一个订阅", topic);
            }
        }
        var subscribers = subscriberMap.get(topic);
        if (subscribers != null) {
            subscribers.remove(consumer);
        }
    }

    // =================== 锁定控制 ===================

    @Override
    public void lock(String topic) {
        lockedTopics.add(topic);
        cancelConsumeSubscribe(topic);
        log.info("Redis topic:{} 已锁定", topic);
    }

    @Override
    public void unlock(String topic) {
        lockedTopics.remove(topic);
        log.info("Redis topic:{} 已解锁", topic);
    }
}
