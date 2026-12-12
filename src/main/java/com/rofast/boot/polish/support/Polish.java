package com.rofast.boot.polish.support;

import com.rofast.boot.common.exceptions.ParamDisallowedException;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.polish.PolishConfig;
import com.rofast.boot.polish.PolishFields;
import com.rofast.boot.polish.PolishNotation;

import java.util.Collection;
import java.util.Map;

 @SuppressWarnings("rawtypes") 
public class Polish {

    public static final PolishFields ID_ONLY = new PolishFields(Modddel.ID);
    public static final PolishFields ALL = null;

    public static PolishNotation of(String pn) {
        return new PolishNotation(pn);
    }

    public static PolishNotation of(String pn,Modddel m) {
        return new PolishNotation(pn).build(m);
    }

    public static PolishNotation of(String pn, Map<String, Object> m) {
        return new PolishNotation(pn).build(m);
    }

    public static PolishNotation of(String pn, Object... params) {
        var sb = new StringBuilder(pn.length() + 16);
        int paramIdx = 0;
        int i = 0;
        while (i < pn.length()) {
            if (i + 4 < pn.length() && pn.charAt(i) == '\'' && pn.charAt(i + 1) == '$'
                    && pn.charAt(i + 2) == '{' && pn.charAt(i + 3) == '}' && pn.charAt(i + 4) == '\'') {
                // 带引号占位符 '${}'：集合展开为 'a','b','c'，标量保留外层引号
                sb.append(paramIdx < params.length ? formatQuoted(params[paramIdx++]) : "'${}'");
                i += 5;
            } else if (i + 2 < pn.length() && pn.charAt(i) == '$' && pn.charAt(i + 1) == '{' && pn.charAt(i + 2) == '}') {
                // 无引号占位符 ${}：集合展开为 a,b,c（用于数字 in），标量按 toString 替换
                sb.append(paramIdx < params.length ? formatPlain(params[paramIdx++]) : "${}");
                i += 3;
            } else {
                sb.append(pn.charAt(i));
                i++;
            }
        }
        return new PolishNotation(sb.toString());
    }

    private static String formatQuoted(Object param) {
        if (param instanceof Collection<?> coll) {
            checkNotEmpty(coll);
            var sb = new StringBuilder();
            boolean first = true;
            for (Object item : coll) {
                if (!first) {
                    sb.append(",");
                }
                first = false;
                sb.append("'").append(escapeQuote(item)).append("'");
            }
            return sb.toString();
        }
        return "'" + escapeQuote(param) + "'";
    }

    private static String formatPlain(Object param) {
        if (param instanceof Collection<?> coll) {
            checkNotEmpty(coll);
            var sb = new StringBuilder();
            boolean first = true;
            for (Object item : coll) {
                if (!first) {
                    sb.append(",");
                }
                first = false;
                sb.append(item);
            }
            return sb.toString();
        }
        return String.valueOf(param);
    }

    private static void checkNotEmpty(Collection<?> coll) {
        if (coll.isEmpty()) {
            throw new ParamDisallowedException(
                    "in/not_in 的集合参数不能为空,请在调用前判空,或用 (1 eq 1) 恒真占位替代该条件");
        }
    }

    private static String escapeQuote(Object item) {
        return escape(String.valueOf(item));
    }

    /**
     * Polish 源码层转义：反斜杠翻倍、单引号转义为 \'，使含特殊字符的值能安全嵌入
     * '...' 字面量，并与 {@link #unescape} 构成精确的一次往返（这是 Polish 语法的
     * 唯一转义口径，SQL 层转义由方言 escapeValue 在编译期单独负责）。
     */
    public static String escape(String raw) {
        if (raw == null) {
            return null;
        }
        return raw.replace("\\", "\\\\").replace("'", "\\'");
    }

    /**
     * {@link #escape} 的逆操作：\\\\ 还原为 \，\' 还原为 '；
     * 非预期的反斜杠序列原样保留，兼容存量语句。
     */
    public static String unescape(String escaped) {
        if (escaped == null || escaped.indexOf('\\') < 0) {
            return escaped;
        }
        var sb = new StringBuilder(escaped.length());
        for (int i = 0; i < escaped.length(); i++) {
            char c = escaped.charAt(i);
            if (c == '\\' && i + 1 < escaped.length()) {
                char n = escaped.charAt(i + 1);
                if (n == '\\' || n == '\'') {
                    sb.append(n);
                    i++;
                    continue;
                }
            }
            sb.append(c);
        }
        return sb.toString();
    }

    public static PolishFields fs(String fields) {
        return new PolishFields(fields);
    }

    public static PolishConfig cfg() {
        return PolishConfig.of();
    }

    public static PolishConfig cfg(int from, int size) {
        return PolishConfig.of(from, size);
    }

    public static PolishConfig all() {
        return PolishConfig.all();
    }

}
