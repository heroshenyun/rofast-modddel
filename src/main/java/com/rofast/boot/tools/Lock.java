package com.rofast.boot.tools;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * The class for managing synchronous locks, using as lock objects.
 * <br/>
 * This class resolves the issue that when using {@code synchronized} to control code blocks, strings with the same
 * value in java may correspond to different memory addresses, making it impossible to directly use strings as lock objects.
 * It also provides the functionality of uniformly creating, storing, and deleting lock objects.
 * <br/>
 * For example:
 * <pre>
 *     {@code
 *     synchronized (Lock.getLocalLock("test")) {
 *             ...
 *     }
 *     }
 * </pre>
 */
public class Lock {

    /**
     * This field represents the value of the lock object.
     */
    @SuppressWarnings("unused")
    private String lockKey;

    /**
     * This field represents the map of the lock object corresponding to the string.
     */
    private static final Map<String, Lock> lockMap = new ConcurrentHashMap<>();

    /**
     * Lock object constructor.
     * @param lockKey The string to be used as the lock object.
     */
    private Lock(String lockKey) {
        this.lockKey = lockKey;
    }

    /**
     * Obtain the lock object corresponding to the specified string.
     * If the lock object does not exist, create and save it first before obtaining it.
     * @param key The string to be used as the lock object.
     * @return The lock object.
     */
    public static synchronized Lock getLocalLock(String key) {
        //注意,如果使用一次性的锁,例如UUID,释放锁后必须调用清除方法,否则将会有太多的锁长期闲置在这里得不到释放,换句话说,也就是内存泄漏?
        return lockMap.computeIfAbsent(key, Lock::new);
    }

    /**
     * Clear the lock object corresponding to the specified string.
     * @param key The string to be used as the lock object.
     * @return The removed lock object, returns null if it does not exist.
     */
    public static synchronized Lock clearLocalLock(String key) {
        return lockMap.remove(key);
    }
}

