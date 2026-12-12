package com.rofast.boot.modddels.mq.interfaze;

import com.rofast.boot.common.anno.ModddelInterface;

import java.util.function.Consumer;

/**
 * 消息队列接口，提供两套消息模型：
 * <ul>
 *   <li>点对点：push / consume — 消息只被一个消费者取走</li>
 *   <li>广播：publish / subscribe — 消息被所有订阅者同时收到，不滞留</li>
 * </ul>
 * 通过配置 modddels.mq.mode 决定底层实现（NONE / SINGLE_INSTANCE / REDIS）。
 */
@ModddelInterface
public interface ModddelMq {

    /** 禁用消息队列，所有操作空跑 */
    String MODE_NONE = "NONE";

    /** 单实例模式，基于内存，不支持跨实例 */
    String MODE_SINGLE_INSTANCE = "SINGLE_INSTANCE";

    /** Redis模式，跨实例点对点 + 广播 */
    String MODE_REDIS = "REDIS";

    // =================== 点对点：push / consume ===================

    /**
     * 点对点发送消息，将消息推入指定 topic 的队列。
     *
     * @param topic 队列名称
     * @param msg   消息内容
     */
    void push(String topic, String msg);

    /**
     * 点对点消费消息，从指定 topic 取走一条消息（消费后即删除）。
     * 若 topic 已锁定，则抛出异常。
     *
     * @param topic 队列名称
     * @return 消息内容，无消息时返回 null
     */
    String consume(String topic);

    /**
     * 点对点订阅消费，启动后台轮询线程持续消费指定 topic。
     * 多实例场景下，各实例通过原子 LPOP 竞争消息，天然实现负载均衡。
     * 轮询间隔带随机抖动，避免多实例同步风暴。
     *
     * @param topic    队列名称
     * @param consumer 消息回调
     */
    void consume(String topic, Consumer<String> consumer);

    /**
     * 取消点对点单次消费，锁定指定 topic 的消费能力。
     *
     * @param topic 队列名称
     */
    void cancelConsume(String topic);

    /**
     * 取消点对点订阅消费，停止指定 topic 的后台轮询线程。
     *
     * @param topic 队列名称
     */
    void cancelConsumeSubscribe(String topic);

    // =================== 广播：publish / subscribe ===================

    /**
     * 广播发送消息，所有订阅了该 topic 的消费者都会收到。
     *
     * @param topic 频道名称
     * @param msg   消息内容
     */
    void publish(String topic, String msg);

    /**
     * 订阅广播频道，注册回调。
     * 若 topic 已锁定，则抛出异常。
     *
     * @param topic    频道名称
     * @param consumer 消息回调
     */
    void subscribe(String topic, Consumer<String> consumer);

    /**
     * 取消广播订阅，移除指定消费者。
     *
     * @param topic    频道名称
     * @param consumer 之前 subscribe 时传入的同一个 Consumer 对象
     */
    void cancelSubscribe(String topic, Consumer<String> consumer);

    // =================== 锁定控制 ===================

    /**
     * 锁定指定 topic，禁止再执行 subscribe 和 consume 操作。
     *
     * @param topic 队列/频道名称
     */
    void lock(String topic);

    /**
     * 解锁指定 topic，恢复 subscribe 和 consume 操作。
     *
     * @param topic 队列/频道名称
     */
    void unlock(String topic);

    // =================== 字段接口 ===================

    /**
     * 获取当前操作的消息主题。
     *
     * @return 主题名称
     */
    String getTopic();

    /**
     * 获取当前操作的消息内容。
     *
     * @return 消息内容
     */
    String getMsg();
}
