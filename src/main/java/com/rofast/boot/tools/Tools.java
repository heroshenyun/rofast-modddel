package com.rofast.boot.tools;

import com.rofast.boot.core.Modddel;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Map;

/**
 * 通用工具类，包含各类封装的基础方法。
 * <p>
 * 提供日期、数据比较、数据类型转换、字符串处理等多种方法。
 * <p>
 * 使用示例：
 * <pre>
 * {@code
 * newValue = Tools.toDouble(value, null);
 * }
 * </pre>
 */
@SuppressWarnings({"rawtypes", "unused"})
public class Tools {

    /**
     * 未删除时间（哨兵值）：delAt 等于该值表示记录存活（未删除）。
     * <p>
     * 数据库列 del_at 为 NOT NULL DEFAULT 该值，逻辑删除时写入 NOW(3)。
     * 存活行键值确定可比，联合唯一索引 (业务字段, del_at) 对存活行真正生效。
     */
    public static final LocalDateTime NOT_DEL_TIME = LocalDateTime.of(1970, 1, 1, 0, 0, 0);

    /**
     * 未删除标记（哨兵值）的 SQL 字符串字面量，由 {@link #NOT_DEL_TIME} 格式化派生，保证单一事实来源。
     * 供框架内部与外部程序拼接 SQL、波兰表达式时引用，避免硬编码哨兵值。
     */
    public static final String NOT_DEL_STR = NOT_DEL_TIME.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss.SSS"));

    private static String servicePrefix = null;

    public static String getServicePrefix() {
        if (servicePrefix == null) {
            String service = SpringUtils.getProperty("modddels.service");
            servicePrefix = service.isBlank() ? "/modddels":  "/" + service.trim() + "/modddels" ;
        }
        return servicePrefix;
    }

    public static String kebabToCamel(String kebab) {
        if (kebab == null || !kebab.contains("-")) {
            return kebab;
        }
        StringBuilder sb = new StringBuilder();
        boolean capitalizeNext = false;
        for (int i = 0; i < kebab.length(); i++) {
            char c = kebab.charAt(i);
            if (c == '-') {
                capitalizeNext = true;
            } else if (capitalizeNext) {
                sb.append(Character.toUpperCase(c));
                capitalizeNext = false;
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    public static String camelToKebab(String camel) {
        if (camel == null) {
            return null;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < camel.length(); i++) {
            char c = camel.charAt(i);
            if (Character.isUpperCase(c)) {
                if (i > 0) {
                    sb.append('-');
                }
                sb.append(Character.toLowerCase(c));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }

    //TODO 支持检查参数，只传入Modddel，依据反射拿到必传字段

    /**
     * 判断传入的多个对象中是否存在空对象。
     *
     * @param objs 可变参数，需要参与判断的多个对象。
     * @return 如果任一参数为空返回 true；否则返回 false。
     */
    public static boolean anyEmpty(Object... objs) {
        for (var o : objs) {
            if (isEmpty(o)) {
                return true;
            }
        }
        return false;
    }

    /**
     * 判断传入的对象是否为空。
     * <br/>
     * 含 null 的对象视为空。
     * Map 和 Collection 对象及其子类使用自身的空判断方法。
     * 字符串类型先去除两端空字符后使用自身的空判断方法。
     * 不符合上述判断的情况一律视为非空。
     *
     * @param o 需要判断是否为空的对象。
     * @return 如果对象为空返回 true；否则返回 false。
     */
    public static boolean isEmpty(Object o) {
        if (o == null) {
            return true;
        }
        if (o instanceof String) {
            return ((String) o).trim().isEmpty();
        }
        if (o instanceof Collection) {
            return ((Collection<?>) o).isEmpty();
        }
        if (o instanceof Map) {
            return ((Map<?, ?>) o).isEmpty();
        }

        return false;
    }

    /**
     * 判断脚手架模型的某个字段是否为空。
     * <br/>
     * 模型为 null 时，判断结果为空。
     * 模型不为 null 时，调用模型自身的 callGetter 方法获取字段值并判断该字段值是否为空。
     *
     * @param o   脚手架中的模型对象。
     * @param key 字段名。
     * @return 如果字段值为空返回 true；否则返回 false。
     */
    public static boolean isEmpty(Modddel o, String key) {
        if (o == null) {
            return true;
        }
        var v = o.callGetter(key);

        return isEmpty(v);
    }


    /**
     * 判断一个对象是否等于某些值中的一个。
     * <br/>
     * 仅以下三种情况视为相等：
     * <ul>
     *     <li>两个对象均为 null。</li>
     *     <li>使用 Object 自带的 equals 方法比较相等。</li>
     *     <li>两者 toString 后使用 Object 自带的 equals 方法比较相等。</li>
     * </ul>
     *
     * @param param          待判断的对象。
     * @param possibleValues 待判断对象的可能值。
     * @return 如果任一可能值等于待判断对象返回 true；否则返回 false。
     */
    public static boolean eq(Object param, Object... possibleValues) {
        for (var v : possibleValues) {
            if (param == null && v == null) {
                return true;
            }
            if (param != null && param.equals(v)) {
                return true;
            }
            if (param != null && v != null && param.toString().equals(v.toString())) {
                return true;
            }
        }
        return false;
    }

    /**
     * 将对象转换为 Boolean 对象。
     * <br/>
     * null 对象直接返回 null。
     *
     * @param o 需要转换的对象。
     * @return 转换后的 Boolean 对象。
     */
    public static Boolean toBoolean(Object o) {
        return o == null ? null : o instanceof Boolean ? (Boolean) o : Boolean.valueOf(o.toString());
    }

    /**
     * 将对象转换为 Boolean 对象。
     * <br/>
     * null 对象返回传入的默认值。
     *
     * @param o            需要转换的对象。
     * @param defaultValue 对象为 null 时的默认值。
     * @return 转换后的 Boolean 对象。
     */
    public static Boolean toBoolean(Object o, Boolean defaultValue) {
        return o == null ? defaultValue : o instanceof Boolean ? (Boolean) o : Boolean.valueOf(o.toString());
    }

    /**
     * 将对象转换为 Double 对象。
     * <br/>
     * null 对象返回传入的默认值。
     *
     * @param o            需要转换的对象。
     * @param defaultValue 对象为 null 时的默认值。
     * @return 转换后的 Double 对象。
     */
    public static Double toDouble(Object o, Double defaultValue) {
        if (o == null) {
            return defaultValue;
        }
        if (o instanceof Number) {
            return ((Number) o).doubleValue();
        }
        return Double.valueOf(removeFormat(o));
    }

    /**
     * 将对象转换为 Double 对象。
     * <br/>
     * null 对象直接返回 null。
     *
     * @param o 需要转换的对象。
     * @return 转换后的 Double 对象。
     */
    public static Double toDouble(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number) {
            return ((Number) o).doubleValue();
        }
        return Double.valueOf(removeFormat(o));
    }

    public static BigDecimal toBigDecimal(Object o, BigDecimal defaultValue) {
        if(o == null) {
            return defaultValue;
        }
        if(o instanceof Double) {
            return BigDecimal.valueOf((Double) o);
        }
        if(o instanceof Integer) {
            return BigDecimal.valueOf((Integer)o);
        }
        if(o instanceof Long) {
            return BigDecimal.valueOf((Long) o);
        }
        var str = removeFormat(o);
        return new BigDecimal(str);
    }

    private static String removeFormat(Object o) {
        return o.toString().replaceAll(",","")
                .replaceAll("\\$","")
                .replaceAll("¥","")
                .replaceAll("\\s","")
                .replaceAll("\\(","")
                .replaceAll("\\)","");
    }

    public static Integer toInteger(Object o, Integer defaultValue) {
        if (o == null) {
            return defaultValue;
        }
        if (o instanceof Number) {
            return ((Number) o).intValue();
        }
        return Integer.valueOf(removeFormat(o));
    }

    /**
     * 将对象转换为 Integer 对象。
     * <br/>
     * null 对象直接返回 null。
     *
     * @param o 需要转换的对象。
     * @return 转换后的 Integer 对象。
     */
    public static Integer toInteger(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number) {
            return ((Number) o).intValue();
        }
        return Integer.valueOf(removeFormat(o));
    }

    /**
     * 将对象转换为 Long 对象。
     * <br/>
     * null 对象返回传入的默认值。
     *
     * @param o            需要转换的对象。
     * @param defaultValue 对象为 null 时的默认值。
     * @return 转换后的 Long 对象。
     */
    public static Long toLong(Object o, Long defaultValue) {
        if (o == null) {
            return defaultValue;
        }
        return toLong(o);
    }

    /**
     * 将对象转换为 Long 对象。
     * <br/>
     * null 对象直接返回 null。
     *
     * @param o 需要转换的对象。
     * @return 转换后的 Long 对象。
     */
    public static Long toLong(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof Number) {
            return ((Number) o).longValue();
        }
        return Long.valueOf(removeFormat(o));
    }

    /**
     * 将对象转换为 String 对象。
     * <br/>
     * null 对象返回传入的默认值。
     * 如果对象是 LocalDateTime，参考 {@link #now()} 生成字符串。
     *
     * @param o            需要转换的对象。
     * @param defaultValue 对象为 null 时的默认值。
     * @return 转换后的 String 对象。
     */
    public static String toString(Object o, String defaultValue) {
        if (o == null) {
            return defaultValue;
        }
        if (o instanceof String) {
            return (String) o;
        }
        if (o instanceof LocalDateTime) {
            return ((LocalDateTime) o).truncatedTo(ChronoUnit.MILLIS).toString();
        }
        return o.toString();
    }

    /**
     * 将对象转换为 String 对象。
     * <br/>
     * null 对象直接返回 null。
     * 如果对象是 LocalDateTime，参考 {@link #now()} 生成字符串。
     *
     * @param o 需要转换的对象。
     * @return 转换后的 String 对象。
     */
    public static String toString(Object o) {
        if (o == null) {
            return null;
        }
        if (o instanceof String) {
            return (String) o;
        }
        if (o instanceof LocalDateTime) {
            return ((LocalDateTime) o).truncatedTo(ChronoUnit.MILLIS).toString();
        }
        return o.toString();
    }

    /**
     * 判断一个字符串是否包含给定的字符串。
     * <br/>
     * 允许使用 {@code %} 进行模式匹配。例如：
     * <ul>
     *     <li>
     *       判断字符串开头是否为 "123"。
     *       <pre>
     *       {@code
     *       var ans1 = Tools.like("1233211234","123"); //true
     *       }
     *       </pre>
     *     </li>
     *     <li>
     *       判断字符串结尾是否为 "123"。
     *       <pre>
     *       {@code
     *       var ans2 = Tools.like("1233211234","%123");    //false
     *       }
     *       </pre>
     *     </li>
     *     <li>
     *       判断字符串是否包含 "123"。
     *       <pre>
     *       {@code
     *       var ans3 = Tools.like("1233211234","%123%");   //true
     *       }
     *       </pre>
     *     </li>
     *     <li>
     *       判断字符串开头是否为 "123"。
     *       <pre>
     *       {@code
     *       var ans4 = Tools.like("1233211234","123%");    //true
     *       }
     *       </pre>
     *     </li>
     * </ul>
     *
     * @param value1     待检查的值。
     * @param expression 待匹配的内容。
     * @return 如果检测到匹配字符串将返回 true，否则返回 false。
     */
    public static boolean like(String value1, String expression) {
        if (expression.startsWith("%") && expression.endsWith("%")) {
            return value1.contains(expression.substring(1, expression.length() - 1));
        } else if (expression.startsWith("%")) {
            return value1.endsWith(expression.substring(1));
        } else if (expression.endsWith("%")) {
            return value1.startsWith(expression.substring(0, expression.length() - 1));
        } else {
            return value1.startsWith(expression);
        }

    }

    /**
     * 获取指定字符串从头开始的指定长度的子串。
     *
     * @param value  原始字符串。
     * @param length 截取长度。
     * @return 截取后的子串。
     */
    public static String subStr(String value, Integer length) {
        if (value == null || value.length() < length) {
            return value;
        }
        return value.substring(0, length);
    }

    public static int indexOf(String[] ss, String s) {
        for (var i = 0; i < ss.length; i++) {
            if (s.equals(ss[i])) {
                return i;
            }
        }
        return -1;
    }

    public static String now(){
        return LocalDateTime.now().truncatedTo(ChronoUnit.MILLIS).toString();
    }

    /**
     * 将时间戳转换为 LocalDateTime。
     *
     * @param timestamp 毫秒级时间戳。
     * @return 对应的 LocalDateTime 对象。
     */
    public static LocalDateTime toTime(long timestamp) {
        return Instant.ofEpochMilli(timestamp).atZone(ZoneId.systemDefault()).toLocalDateTime();
    }

    /**
     * 将列表反转为新列表，不修改原列表。
     *
     * @param list 原始列表。
     * @return 反转后的新列表。
     */
    public static <T> List<T> reverse(List<T> list) {
        if (list == null) return null;
        var result = new ArrayList<T>(list.size());
        for (int i = list.size() - 1; i >= 0; i--) {
            result.add(list.get(i));
        }
        return result;
    }

}
