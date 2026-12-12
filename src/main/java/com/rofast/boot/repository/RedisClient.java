package com.rofast.boot.repository;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

import com.rofast.boot.tools.Tools;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Component;


/**
 * A util class for Redis operations.
 * <p>
 * This class provides methods to perform various operations on Redis such as setting, getting, deleting keys, and more.
 * It also includes utility methods for common tasks like checking if a key exists, setting an expiration time, etc.
 * </p>
 * For example:
 * <pre>
 * {@code
 *  @Autowired
 *  private RedisClient redisClient;
 *  redisClient.set("myKey", "myValue");
 *  String value = redisClient.get("myKey");
 * }
 * </pre>
 * This class uses Spring's {@link RedisTemplate} to interact with Redis.
 */
@Log4j2
@Component
@SuppressWarnings("unused")
public final class RedisClient {
    /**
     * This field is used to interact with Redis. It is automatically injected by Spring when the bean is created.
     */
    @Autowired(required = false)
    private RedisTemplate<String, Object> redisTemplate;

    public RedisTemplate<String, Object> getRedisTemplate() {
        return redisTemplate;
    }

    // =============================common============================

    /**
     * This method is used to set the timeout time (in seconds) for a key.
     *
     * @param key  The key to set the timeout for.
     * @param time The timeout time in seconds.
     */
    public void expire(String key, long time) {
        try {
            if (time > 0) {
                redisTemplate.expire(key, time, TimeUnit.SECONDS);
            }
        } catch (Exception e) {
            log.error("设置失效时间失败", e);
            throw new RuntimeException("设置失效时间失败", e);
        }
    }

    /**
     * This method is used to get the timeout time (in seconds) for the specified key.
     *
     * @param key The key to get the timeout for.It should not be null.
     * @return The timeout time in seconds, or -1 if the key does not exist and 0 if the key exists but has no associated timeout.
     */
    public Long getExpire(String key) {

        return redisTemplate.getExpire(key, TimeUnit.SECONDS);
    }

    /**
     * This method is used to determine whether a specified key exists in the Redis database.
     *
     * @param key The key to check for existence in the Redis database.It should not be null.
     * @return true if the key exists, false otherwise.
     */
    public Boolean hasKey(String key) {
        try {
            return redisTemplate.hasKey(key);
        } catch (Exception e) {
            log.error("hasKey方法调用失败", e);
            throw new RuntimeException("设置失效时间失败", e);
        }
    }

    /**
     * This method is used to delete the specified key from the Redis database.
     *
     * @param key The key to be del_at from the Redis database. It can be a single key or multiple keys separated by spaces.
     */
    public void del(String... key) {
        if (key != null && key.length > 0) {
            if (key.length == 1) {
                redisTemplate.delete(key[0]);
            } else {
                redisTemplate.delete(List.of(key));
            }
        }
    }
    // ============================String=============================

    /**
     * This method is used to get the common value or null of a specified key from the Redis database.
     *
     * @param key The key to get the common value from the Redis database. It should not be null.
     * @return The common value of the specified key or null if the key does not exist.
     */
    public Object get(String key) {
        return key == null ? null : redisTemplate.opsForValue().get(key);
    }

    /**
     * This method is used to get multiple keys' values from the Redis database.
     *
     * @param keys The list of keys whose values are to be retrieved from the Redis database. It should not be null or empty.
     * @return A list of values corresponding to the keys provided.
     * If a key does not exist, it will be represented by null in the returned list.
     */
    public List<Object> get(List<String> keys) {
        return Tools.isEmpty(keys) ? null : redisTemplate.opsForValue().multiGet(keys);
    }

    /**
     * This method is used to set the common value for a specified key in the Redis database.
     *
     * @param key   The key to set the common value for in the Redis database. It should not be null.
     * @param value The common value to set for the specified key in the Redis database.
     * @return true if the operation is successful, otherwise false.
     */
    public boolean set(String key, Object value) {
        try {
            redisTemplate.opsForValue().set(key, value);
            return true;
        } catch (Exception e) {
            log.error("缓存存入失败", e);
            return false;
        }
    }

    /**
     * This method is used to set the common value for a specified key in the Redis database with an expiration time.
     *
     * @param key   The key to set the common value for in the Redis database. It should not be null.
     * @param value The common value to set for the specified key in the Redis database.
     * @param time  The expiration time in seconds. If the value is less than or equal to 0, it will be stored indefinitely.
     * @return true if the operation is successful, otherwise false.
     */
    public boolean set(String key, Object value, long time) {
        try {
            if (time > 0) {
                redisTemplate.opsForValue().set(key, value, time, TimeUnit.SECONDS);
            } else {
                set(key, value);
            }
            return true;
        } catch (Exception e) {
            log.error("redis存入失败", e);
            return false;
        }
    }

    /**
     * This method implements incremental operations on the Redis database.
     * It increments the value of a specified key by a given amount.
     *
     * @param key   The key whose value needs to be incremented. It should not be null.
     * @param delta The amount by which the value of the specified key should be incremented. It must be greater than 0.
     * @return The new value after incrementing, or null if there is an error.
     */
    public Long incr(String key, long delta) {
        if (delta < 0) {
            throw new RuntimeException("递增因子必须大于0");
        }
        return redisTemplate.opsForValue().increment(key, delta);
    }

    /**
     * This method implements decremental operations on the Redis database.
     *
     * @param key   The key whose value needs to be decremented. It should not be null.
     * @param delta The amount by which the value of the specified key should be decremented. It must be greater than 0.
     */
    public Long decr(String key, long delta) {
        if (delta < 0) {
            throw new RuntimeException("递减因子必须大于0");
        }
        return redisTemplate.opsForValue().increment(key, -delta);
    }
    // ================================Map=================================

    /**
     * This method retrieves a value from the Redis hash stored at the specified key and field.
     *
     * @param key  The Redis hash key. It should not be null.
     * @param item The field within the hash whose value is to be retrieved. It should not be null.
     * @return The value associated with the specified hash key and field, or null if the key or field does not exist in the hash.
     */
    public Object hget(String key, String item) {
        return redisTemplate.opsForHash().get(key, item);
    }

    /**
     * This method retrieves a map of values from the Redis hash stored at the specified key.
     *
     * @param key The Redis hash key. It should not be null.
     * @return A map of values associated with the specified hash key and all its fields.
     */
    public Map<Object, Object> hmget(String key) {
        return redisTemplate.opsForHash().entries(key);
    }

    /**
     * This method retrieves multiple values from the Redis hash stored at the specified key for a list of fields.
     *
     * @param key   The Redis hash key. It should not be null.
     * @param items The list of fields within the hash whose values are to be retrieved. It should not be null.
     * @return A list of values associated with the specified hash key and the provided fields.
     */
    public List<Object> hMultiGet(String key, List<Object> items) {
        return redisTemplate.opsForHash().multiGet(key, items);
    }

    /**
     * This method is used to set multiple fields and their values in a Redis hash stored at the specified key.
     *
     * @param key The Redis hash key. It should not be null.
     * @param map The map containing the fields and their corresponding values to be set in the Redis hash.
     * @return true if the operation is successful; otherwise, false.
     */
    public boolean hmset(String key, Map<String, Object> map) {
        try {
            redisTemplate.opsForHash().putAll(key, map);
            return true;
        } catch (Exception e) {
            log.error("hmset失败", e);
            return false;
        }
    }

    /**
     * This method is used
     * to set multiple fields and their values in a Redis hash stored at the specified key with an expiration time.
     *
     * @param key  The Redis hash key. It should not be null.
     * @param map  The map containing the fields and their corresponding values to be set in the Redis hash.
     * @param time The expiration time in seconds. If the time is less than or equal to zero, it will not set an expiration time.
     * @return true if the operation is successful; otherwise, false.
     */
    public boolean hmset(String key, Map<String, Object> map, long time) {
        try {
            redisTemplate.opsForHash().putAll(key, map);
            if (time > 0) {
                expire(key, time);
            }
            return true;
        } catch (Exception e) {
            log.error("HashSet 设置失败", e);
            return false;
        }
    }

    /**
     * This method is used to set a single field and its value in a Redis hash stored at the specified key.
     * If the field already exists in the hash, its value will be overwritten.
     *
     * @param key   The Redis hash key. It should not be null.
     * @param item  The field in the Redis hash. It should not be null.
     * @param value The value to be set in the Redis hash.
     * @return true if the operation is successful; otherwise, false.
     */
    public boolean hset(String key, String item, Object value) {
        try {
            redisTemplate.opsForHash().put(key, item, value);
            return true;
        } catch (Exception e) {
            log.error("向一张hash表中放入数据,如果不存在将创建,失败", e);
            return false;
        }
    }

    /**
     * This method is used
     * to set a single field and its value in a Redis hash stored at the specified key with an expiration time.
     * If the field already exists in the hash,
     * its value will be overwritten and the expiration time will be overwritten as well.
     *
     * @param key   The Redis hash key. It should not be null.
     * @param item  The field in the Redis hash. It should not be null.
     * @param value The value to be set in the Redis hash.
     * @param time  The expiration time in seconds. If the value is less than or equal to 0, the key will not expire.
     * @return true if the operation is successful; otherwise, false.
     */
    public boolean hset(String key, String item, Object value, long time) {
        try {
            redisTemplate.opsForHash().put(key, item, value);
            if (time > 0) {
                expire(key, time);
            }
            return true;
        } catch (Exception e) {
            log.error("向一张hash表中放入数据,如果不存在将创建,失败", e);
            return false;
        }
    }

    /**
     * This method is used to delete fields from a Redis hash stored at the specified key.
     *
     * @param key  The Redis hash key from which fields are to be del_at. It should not be null.
     * @param item The fields to be del_at from the Redis hash. It should not be null.
     */
    public void hdel(String key, Object... item) {
        redisTemplate.opsForHash().delete(key, item);
    }

    /**
     * This method checks if a field exists in a Redis hash stored at the specified key.
     *
     * @param key  The Redis hash key where the field is stored. It should not be null.
     * @param item The field to check for existence in the Redis hash. It should not be null.
     * @return true if the field exists in the Redis hash, false otherwise.
     */
    public boolean hHasKey(String key, String item) {
        return redisTemplate.opsForHash().hasKey(key, item);
    }

    /**
     * This method implements incremental operations on the value of a hash field stored at the specified key.
     * If the field or the hash key does not exist in the hash,
     * it is set with the value of the increment value and return.
     *
     * @param key  The Redis hash key where the field is stored. It should not be null.
     * @param item The field to be incremented in the Redis hash. It should not be null.
     * @param by   The value to increment the field by.
     *             If this value is positive, the field's value will be increased; if negative, it will be decreased.
     * @return The new value of the field after incrementing or decrementing.
     */
    public double hincr(String key, String item, long by) {
        return redisTemplate.opsForHash().increment(key, item, by);
    }

    /**
     * This method implements decremental operations on the value of a hash field stored at the specified key.
     * If the field or the hash key does not exist in the hash,
     * it is set with the value of the increment value and return.
     *
     * @param key  The Redis hash key where the field is stored. It should not be null.
     * @param item The field to be decremented in the Redis hash. It should not be null.
     * @param by   The value to decrement the field by.
     *             If this value is positive, the field's value will be decreased; if negative, it will be increased.
     * @return The new value of the field after decrementing it by the specified amount.
     */
    public double hdecr(String key, String item, long by) {
        return redisTemplate.opsForHash().increment(key, item, -by);
    }
    // ============================set=============================

    /**
     * This method retrieves all elements in the set stored at the specified key.
     *
     * @param key The Redis set key from which to retrieve elements. It should not be null.
     * @return A Set containing all elements in the set, or an empty set if no elements are present.
     */
    public Set<Object> sGet(String key) {
        try {
            return redisTemplate.opsForSet().members(key);
        } catch (Exception e) {
            log.error("根据key获取Set中的所有值,失败", e);
            return null;
        }
    }

    /**
     * This method checks if a value exists in the set stored at the specified key.
     *
     * @param key   The Redis set key to check. It should not be null.
     * @param value The value to check for existence in the set. It should not be null.
     * @return true if the value exists in the set, false otherwise.
     */
    public Boolean sHasKey(String key, Object value) {
        try {
            return redisTemplate.opsForSet().isMember(key, value);
        } catch (Exception e) {
            log.error("根据value从一个set中查询,是否存在,失败", e);
            return false;
        }
    }

    /**
     * This method adds one or more values to the set stored at the specified key.
     *
     * @param key    The Redis set key to which the values should be added. It should not be null.
     * @param values The values to add to the set. It can be a varargs of objects.
     * @return The number of elements added to the set.
     */
    public Long sSet(String key, Object... values) {
        try {
            return redisTemplate.opsForSet().add(key, values);
        } catch (Exception e) {
            log.error("将数据放入set缓存,失败", e);
            return 0L;
        }
    }

    /**
     * This method adds one or more values to the set stored at the specified key with an expiration time.
     *
     * @param key    The Redis set key to which the values should be added. It should not be null.
     * @param time   The expiration time in seconds. If the value is less than or equal to 0, it will not expire.
     * @param values The values to add to the set. It can be a varargs of objects.
     * @return The number of elements added to the set, or null if an error occurred.
     */
    public Long sSetAndTime(String key, long time, Object... values) {
        try {
            Long count = redisTemplate.opsForSet().add(key, values);
            if (time > 0) {
                expire(key, time);
            }
            return count;
        } catch (Exception e) {
            log.error("将set数据放入缓存,失败", e);
            return 0L;
        }
    }

    /**
     * This method gets the size of the set stored at the specified key.
     *
     * @param key The Redis set key whose size should be retrieved. It should not be null.
     * @return The size of the set stored at the specified key, or 0 if an error occurred.
     */
    public Long sGetSetSize(String key) {
        try {
            return redisTemplate.opsForSet().size(key);
        } catch (Exception e) {
            log.error("获取set缓存的长度,失败", e);
            return 0L;
        }
    }

    /**
     * This method removes one or more members from a set stored at the specified key.
     *
     * @param key    The Redis set key from which members should be removed. It should not be null.
     * @param values The members to be removed from the set. It should not be null.
     * @return The number of members that were removed from the set, or 0 if no member was removed.
     */
    public Long setRemove(String key, Object... values) {
        try {
            return redisTemplate.opsForSet().remove(key, values);
        } catch (Exception e) {
            log.error("setRemove,失败", e);
            return 0L;
        }
    }
    // ===============================list=================================

    /**
     * This method retrieves elements from a list stored at the specified key,
     * starting at the given start index and ending at the given end index.
     *
     * @param key   The Redis list key from which elements should be retrieved. It should not be null.
     * @param start The starting index of the elements to be retrieved. It should not be null.
     * @param end   The ending index of the elements to be retrieved. -1 means the end of the list. It should not be null.
     * @return A List of objects representing the elements retrieved from the list, or null if an error occurs.
     */
    public List<Object> lGet(String key, long start, long end) {
        try {
            return redisTemplate.opsForList().range(key, start, end);
        } catch (Exception e) {
            log.error("lGet,失败", e);
            return null;
        }
    }

    /**
     * This method retrieves the size of a list stored at the specified key.
     *
     * @param key The Redis list key whose size should be retrieved. It should not be null.
     * @return The size of the list stored at the specified key, or 0 if an error occurs.
     */
    public Long lGetListSize(String key) {
        try {
            return redisTemplate.opsForList().size(key);
        } catch (Exception e) {
            log.error("lGetListSize,失败", e);
            return 0L;
        }
    }

    /**
     * This method retrieves an element from a list stored at the specified key by its index.
     *
     * @param key   The Redis list key from which the element should be retrieved. It should not be null.
     * @param index The index of the element to be retrieved within the list. It should not be null.
     * @return The element at the specified index in the list, or null if an error occurs.
     */
    public Object lGetIndex(String key, long index) {
        try {
            return redisTemplate.opsForList().index(key, index);
        } catch (Exception e) {
            log.error("lGetIndex,失败", e);
            return null;
        }
    }

    /**
     * This method inserts an element into a list stored at the specified key.
     *
     * @param key       The Redis list key to which the element should be added. It should not be null.
     * @param value     The element to be added to the list. It should not be null.
     * @param fromRight If true, the element is added to the right end of the list; if false, it is added to the left end.
     * @return True if the element was successfully added to the list, false otherwise.
     */
    public Boolean lSet(String key, Object value, boolean fromRight) {
        try {
            if (fromRight) {
                redisTemplate.opsForList().rightPush(key, value);
            } else {
                redisTemplate.opsForList().leftPush(key, value);
            }

            return true;
        } catch (Exception e) {
            log.error("lSet,失败", e);
            return false;
        }
    }

    /**
     * This method inserts an element into a list stored at the specified key with an expiration time.
     *
     * @param key       The Redis list key to which the element should be added. It should not be null.
     * @param value     The element to be added to the list. It should not be null.
     * @param time      The expiration time for the list in seconds. If it is less than or equal to 0, no expiration will be set.
     * @param fromRight If true, the element is added to the right end of the list; if false, it is added to the left end.
     * @return True if the element was successfully added to the list with an expiration time, false otherwise.
     */
    public Boolean lSet(String key, Object value, long time, boolean fromRight) {
        try {
            if (fromRight) {
                redisTemplate.opsForList().rightPush(key, value);
            } else {
                redisTemplate.opsForList().leftPush(key, value);
            }
            if (time > 0) {
                expire(key, time);
            }
            return true;
        } catch (Exception e) {
            log.error("lSet,失败", e);
            return false;
        }
    }

    /**
     * This method inserts multiple elements into a list stored at the specified key with an expiration time.
     *
     * @param key       The Redis list key to which the elements should be added. It should not be null.
     * @param value     The list of elements to be added to the Redis list. It should not be null.
     * @param fromRight If true, the elements are added to the right end of the list; if false, they are added to the left end.
     * @return True if the elements were successfully added to the list, false otherwise.
     */
    public Boolean lSetAll(String key, List<Object> value, boolean fromRight) {
        try {
            if (fromRight) {
                redisTemplate.opsForList().rightPushAll(key, value);
            } else {
                redisTemplate.opsForList().leftPushAll(key, value);
            }

            return true;
        } catch (Exception e) {
            log.error("lSet,失败", e);
            return false;
        }
    }

    /**
     * This method inserts multiple elements into a list stored at the specified key with an expiration time.
     *
     * @param key       The Redis list key to which the elements should be added. It should not be null.
     * @param value     The list of elements to be added to the Redis list. It should not be null.
     * @param time      The expiration time for the list in seconds. If it is less than or equal to 0, no expiration will be set.
     * @param fromRight If true, the elements are added to the right end of the list; if false, they are added to the left end.
     * @return True if the elements were successfully added to the list with an expiration time, false otherwise.
     */
    public Boolean lSetAll(String key, List<Object> value, long time, boolean fromRight) {
        try {
            if (fromRight) {
                redisTemplate.opsForList().rightPushAll(key, value);
            } else {
                redisTemplate.opsForList().leftPushAll(key, value);
            }
            if (time > 0) {
                expire(key, time);
            }
            return true;
        } catch (Exception e) {
            log.error("lSet,失败", e);
            return false;
        }
    }

    /**
     * This method updates an element at a specified index in a list stored at the given key.
     *
     * @param key   The Redis list key where the element is to be updated. It should not be null.
     * @param index The position in the list where the element is to be updated. It should not be negative.
     * @param value The new value to be set at the specified index in the list. It should not be null.
     * @return True if the element was successfully updated in the list with an expiration time, false otherwise.
     */
    public Boolean lUpdateIndex(String key, long index, Object value) {
        try {
            redisTemplate.opsForList().set(key, index, value);
            return true;
        } catch (Exception e) {
            log.error("lUpdateIndex,失败", e);
            return false;
        }
    }

    /**
     * This method removes elements from a list stored at the given key based on the count parameter.
     *
     * @param key   The Redis list key from which elements are to be removed. It should not be null.
     * @param count The count parameter specifies the number of elements to remove: if count is:
     *              - positive, remove elements equal to value moving forward from beginning (left).
     *              - negative, remove elements equal to value moving backward from end (right).
     *              - zero, remove all elements equal to value.
     * @param value The value of the elements to be removed from the list. It should not be null.
     * @return The number of elements removed from the list. If no element is found to remove, it returns 0.
     */
    public Long lRemove(String key, long count, Object value) {
        try {
            return redisTemplate.opsForList().remove(key, count, value);
        } catch (Exception e) {
            log.error("lRemove,失败", e);
            return 0L;
        }
    }

    /**
     * This method trims a list stored at the given key to keep only the specified range of elements.
     *
     * @param key   The Redis list key whose elements are to be trimmed. It should not be null.
     * @param start The start index of the range to keep.Includes elements at this index.
     * @param stop  The stop index of the range to keep.Includes elements at this index.
     * @return True if the trimming is successful, false otherwise.
     */
    public boolean lTrim(String key, long start, long stop) {
        try {
            redisTemplate.opsForList().trim(key, start, stop);
            return true;
        } catch (Exception e) {
            log.error("lRemove,失败", e);
            return false;
        }
    }

    /**
     * This method pops an element from the left or right of a list stored at the given key.
     *
     * @param key       The Redis list key from which to pop an element. It should not be null.
     * @param fromRight True to pop from the right side of the list, false to pop from the left side.
     * @return The popped element if successful, or null if the operation fails.
     */
    public Object pop(String key, boolean fromRight) {
        try {
            return fromRight ? redisTemplate.opsForList().rightPop(key) : redisTemplate.opsForList().leftPop(key);
        } catch (Exception e) {
            log.error("pop,失败", e);
            return null;
        }
    }

    public Object blpop(String key, long timeoutSeconds) {
        try {
            return redisTemplate.opsForList().leftPop(key, timeoutSeconds, TimeUnit.SECONDS);
        } catch (Exception e) {
            log.error("blpop,失败", e);
            return null;
        }
    }

    /**
     * Set a key's value if the key does not already exist in Redis.
     * This is an atomic operation (SETNX).
     *
     * @param key   The key to set.
     * @param value The value to set.
     * @param time  The expiration time in seconds.
     * @return true if the key was set (did not exist before), false otherwise.
     */
    public boolean setIfAbsent(String key, String value, long time) {
        try {
            Boolean result = redisTemplate.opsForValue().setIfAbsent(key, value, time, TimeUnit.SECONDS);
            return result != null && result;
        } catch (Exception e) {
            log.error("setIfAbsent,失败", e);
            return false;
        }
    }

    public boolean setIfAbsent(String key, String value) {
        try {
            Boolean result = redisTemplate.opsForValue().setIfAbsent(key, value);
            return result != null && result;
        } catch (Exception e) {
            log.error("setIfAbsent,失败", e);
            return false;
        }
    }

}
