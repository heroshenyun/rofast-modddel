package com.rofast.boot.tools;

import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * A utility class used for handling thread variables.
 * <br/>
 * This class defines the storage of thread variables and provides methods for obtaining, setting, and clearing
 * thread variables.
 * <br/>
 * For example:
 * <pre>
 *     {@code
 *      var map = ThreadLocalTools.setLang(lang);
 *     }
 * </pre>
 */
@SuppressWarnings("unused")
public class ThreadLocalTools {

    /**
     * This field defines a constant that means the user's id.
     */
    public static final String MODDDEL_USER_ID = "Moddel-User-ID";
    public static final String MODDDEL_ROLE_ID = "Moddel-Role-ID";
    /**
     * 用户类型
     */
    public static final String MODDDEL_USER_TYPE = "Moddel-User-Type";
    /**
     * This field defines a constant that means the name of the user.
     */
    public static final String MODDDEL_USER_NAME = "Modddel-User-Name";
    /**
     * This field defines a constant that means the user's language.
     */
    public static final String MODDDEL_LANG = "Modddel-Lang";
    /**
     * This field defines a constant that means the client type.
     */
    public static final String MODDDEL_CLIENT_TYPE = "Modddel-Client-Type";
    /**
     * This field defines a constant that means the source IP.
     */
    public static final String Modddel_IP = "Modddel-IP";

    /**
     * This field defines a constant that means the tenant id.
     */
    public static final String MODDDEL_TNT_ID = "Modddel-Tnt-ID";

    /**
     * This field defines a constant that means skipping data rule filtering.
     * Developers can set this flag to bypass data rule filtering for specific internal queries.
     */
    public static final String MODDDEL_SKIP_DATA_RULE = "Modddel-Skip-Data-Rule";

    public static final String MODDDEL_INIT_DATA = "Modddel-Init-Data";

    public static final String MODDDEL_WS_SESSION_ID = "Modddel-Ws-Session-Id";
    public static final String MODDDEL_WS_MESSAGE_ID = "Modddel-Ws-Message-Id";
    public static final String MODDDEL_WS_EVENT = "Modddel-Ws-Event";
    public static final String MODDDEL_WS_END_FLAG = "Modddel-Ws-End-Flag";

    /**
     * This field defines a constant that means the commander user id (the real human user who issued the command).
     * In delegated-operation scenarios, userId/userName may belong to a virtual user,
     * while cmderId/cmderName preserves the identity of the actual human user who triggered the action.
     * May be null when no delegation is involved.
     */
    public static final String CMDER_ID = "cmderId";
    /**
     * This field defines a constant that means the commander user name (the real human user who issued the command).
     * May be null when no delegation is involved.
     */
    public static final String CMDER_NAME = "cmderName";

    private static final ThreadLocal<Map<String, String>> threadLocal = new InheritableThreadLocal<>();

    /**
     * Obtain the variable map of the current thread.
     *
     * @return The value of the {@code threadLocal} field of the current thread.
     */
    public static Map<String, String> getMap() {
        if (threadLocal.get() == null) {
            threadLocal.set(new ConcurrentHashMap<>());
        }
        return threadLocal.get();
    }

    /**
     * Set custom thread variable of the current thread.
     *
     * @param key   The name of the custom thread variable.
     * @param value The value of the custom thread variable
     */
    public static void set(String key, String value) {
        getMap().put(key, value);
    }

    /**
     * Get custom thread variable of the current thread.
     *
     * @param key The name of the custom thread variable.
     */
    public static String get(String key) {
        return getMap().get(key);
    }

    /**
     * Set the user id of the current thread.
     *
     * @param userId The user id.
     */
    public static void setUserId(String userId) {
        getMap().put(MODDDEL_USER_ID, userId);
    }

    /**
     * Set the username of the current thread.
     *
     * @param userName The username.
     */
    public static void setUserName(String userName) {
        getMap().put(MODDDEL_USER_NAME, userName);
    }

    /**
     * Set the tenant id of the current thread.
     */
    public static void setTntId(String tntId) {
        getMap().put(MODDDEL_TNT_ID, tntId);
    }

    /**
     * Get the tenant id of the current thread.
     */
    public static String getTntId() {
        return getMap().get(MODDDEL_TNT_ID);
    }

    /**
     * Get the user id of the current thread.
     *
     * @return The user id.
     */
    public static String getUserId() {
        return getMap().get(MODDDEL_USER_ID);
    }

    /**
     * Get the username of the current thread.
     *
     * @return The username.
     */
    public static String getUserName() {
        return getMap().get(MODDDEL_USER_NAME);
    }
    public static String getUserType() {
        return getMap().get(MODDDEL_USER_TYPE);
    }

    /**
     * Get the language code of the current thread.
     *
     * @return The language code.
     */
    public static String getLang() {
        return getMap().get(MODDDEL_LANG);
    }

    /**
     * Set the language code of the current thread.
     *
     * @param lang
     */
    public static void setLang(String lang) {
        getMap().put(MODDDEL_LANG, lang);
    }

    /**
     * Clear the variable map of the current thread.
     */
    public static void clear() {
        threadLocal.remove();
    }

    /**
     * Remove a specific key from the current thread's variable map.
     *
     * @param key The key to remove.
     */
    public static void remove(String key) {
        getMap().remove(key);
    }

    public static Map<String, String> snapshot() {
        Map<String, String> current = threadLocal.get();
        if (current == null) return new HashMap<>();
        return new HashMap<>(current);
    }

    public static void restore(Map<String, String> ctx) {
        threadLocal.set(ctx);
    }

    public static void clearSnapshot() {
        threadLocal.remove();
    }

    public static void setWsSessionId(String sessionId) {
        getMap().put(MODDDEL_WS_SESSION_ID, sessionId);
    }

    public static String getWsSessionId() {
        return getMap().get(MODDDEL_WS_SESSION_ID);
    }

    public static void setWsMessageId(String messageId) {
        getMap().put(MODDDEL_WS_MESSAGE_ID, messageId);
    }

    public static String getWsMessageId() {
        return getMap().get(MODDDEL_WS_MESSAGE_ID);
    }

    public static void setWsEvent(String event) {
        getMap().put(MODDDEL_WS_EVENT, event);
    }

    public static String getWsEvent() {
        return getMap().get(MODDDEL_WS_EVENT);
    }

    public static void setWsEndFlag(boolean end) {
        getMap().put(MODDDEL_WS_END_FLAG, String.valueOf(end));
    }

    public static boolean getWsEndFlag() {
        return "true".equalsIgnoreCase(getMap().get(MODDDEL_WS_END_FLAG));
    }

    /**
     * Get the commander user id of the current thread.
     * <br/>
     * In delegated-operation scenarios, this returns the real human user id who issued the command,
     * as opposed to {@link #getUserId()} which may return a virtual user id.
     *
     * @return The commander user id, or null if not set (no delegation).
     */
    public static String getCmderId() {
        return get(CMDER_ID);
    }

    /**
     * Get the commander user name of the current thread.
     * <br/>
     * In delegated-operation scenarios, this returns the real human user name who issued the command,
     * as opposed to {@link #getUserName()} which may return a virtual user name.
     *
     * @return The commander user name, or null if not set (no delegation).
     */
    public static String getCmderName() {
        return get(CMDER_NAME);
    }

    /**
     * Build the audit "By" string for crtBy / updBy fields.
     * <br/>
     * Format:
     * <ul>
     *   <li>Direct operation (cmderName is null): {@code userType:userName}</li>
     *   <li>Delegated operation (cmderName is set): {@code userType:userName cmdBy:cmderName:cmderId}</li>
     * </ul>
     *
     * @return The audit string, or null if userName is null.
     */
    public static String gainAuditBy() {
        String userName = getUserName();
        if (userName == null) {
            return null;
        }
        String base = getUserType() + ":" + userName;
        String cmderName = getCmderName();
        if (cmderName != null) {
            base += " cmdBy:" + cmderName + ":" + getCmderId();
        }
        return base;
    }

    /**
     * Build the audit "By" string for delete operations.
     * <br/>
     * Same format as {@link #gainAuditBy()}, but falls back to userName only
     * (without userType prefix) when cmderName is null, preserving legacy delete behavior.
     *
     * @return The audit string, or null if userName is null.
     */
    public static String gainAuditByForDelete() {
        String userName = getUserName();
        if (userName == null) {
            return null;
        }
        String cmderName = getCmderName();
        if (cmderName != null) {
            return getUserType() + ":" + userName + " cmdBy:" + cmderName + ":" + getCmderId();
        }
        return userName;
    }

}
