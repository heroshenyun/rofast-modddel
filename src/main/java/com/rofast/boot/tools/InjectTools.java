package com.rofast.boot.tools;

import com.rofast.boot.common.anno.WebInterface;
import com.rofast.boot.common.exceptions.ConfigException;
import com.rofast.boot.core.db.DbModddel;
import com.rofast.boot.i18n.I18nEnv;
import com.rofast.boot.modddels.env.ModddelDefine;
import com.rofast.boot.modddels.env.ModddelField;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.modddels.env.support.SelectionItem;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyField;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.common.exceptions.UnsupportedFieldException;
import com.rofast.boot.modddels.http.support.RequestMethod;

import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.ParameterizedType;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.sql.Timestamp;
import java.util.*;

/**
 * A utility class for identifying and injecting scaffolding model.
 * <br/>
 * This class provides various methods related to identifying scaffold models and registering models into scaffold systems.
 * <br/>
 * For Example:
 * <pre>
 *     {@code
 *     var fs = InjectTools.getAllField(clazz);
 *     }
 * </pre>
 */
@SuppressWarnings({"unchecked", "rawtypes"})
public class InjectTools {


    /**
     * This method is used to obtain the simple name or full name of the Methood object.
     * <br/>
     * When the name of the Method object is in the form of {@code "xxx"} or {@code "xxx()"}, return a simple name in
     * the form of {@code "xxx"}.
     * <br/>
     * When the name of the Method object is in the form of {@code "zzz.xxx.xxx"} or {@code "zzz.xxx.xxx()"},
     * return the name in the form of {@code "xxx.xxx()"}.
     *
     * @param method The Method object.
     * @return The method name.
     */
    public static String shortMethodName(Method method) {
        if (method == null) {
            return "Method is Null, check it";
        }
        var name = method.getName();
        var idx = name.indexOf('(');
        if (idx < 0) {
            return name;
        }
        name = name.substring(0, idx);
        var ss = name.split("\\.");
        if (ss.length < 2) {
            return name;
        }
        return ss[ss.length - 2] + "." + ss[ss.length - 1] + "()";
    }

    /**
     * This method is used to obtain all the fields defined by the class, including those inherited from the parent
     * class and above.
     * <br/>
     * The field list returned by this method is in the following order: inherited fields are placed at the front,
     * except that the fields of {@link DbModddel} are fixed at the back.
     *
     * @param clazz The class you want to get all fields.
     * @return The fields list of the class.
     */
    public static List<Field> getAllField(Class<?> clazz) {
        var c = clazz;
        List<Field> fs = new ArrayList<Field>();
        List<Field> dbfs = new ArrayList<Field>();
        while (c.getSuperclass() != null) {
            if (DbModddel.class.isAssignableFrom(c)) {
                dbfs.addAll(List.of(c.getDeclaredFields()));
            } else {
                fs.addAll(0, List.of(c.getDeclaredFields()));
            }
            c = c.getSuperclass();
        }
        fs.addAll(dbfs);
        return fs;
    }


    /**
     * Determine whether the specified class is a subclass of a certain class.
     *
     * @param clazz      The specified class.
     * @param superClass The class which maybe the specified class's superclass.
     * @param <T>        Generic type, indicating the type of the specified class.
     * @return Result of Judgment.
     */
    public static <T extends Modddel> boolean hasExtend(Class<T> clazz, Class superClass) {
        Class c = clazz;
        while (c.getSuperclass() != null) {
            if (c.getName().equals(superClass.getName())) {
                return true;
            }
            c = c.getSuperclass();
        }
        return false;

    }


    /**
     * Call the set method of the specified field of the specified object and set it to the specified value.
     *
     * @param obj   The specified object to set.
     * @param field The specified field name to set.
     * @param value The specified value to set.
     */
    public static void callSetter(Object obj, Field field, Object value) {
        if (value == null) {
            return;
        }
        try {
            Method method = obj.getClass().getMethod(fieldSetter(field.getName()), field.getType());
            method.invoke(obj, value);
        } catch (NoSuchMethodException | InvocationTargetException | IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    public static Object convertFieldValue(IReadOnlyField field, Object value) {
        if (value == null) {
            return null;
        }
        if (field.getClazz().isInstance(value)) {
            return value;
        }
        if (FieldType.StringField.name().equals(field.getFieldType())) {
            return value.toString();
        } else if (FieldType.TimeField.name().equals(field.getFieldType())) {
            if (value instanceof LocalDateTime) {
                return value;
            } else if (value instanceof Timestamp ts) {
                return ts.toLocalDateTime();
            } else if (value instanceof Date date) {
                return date.toInstant().atZone(java.time.ZoneId.systemDefault()).toLocalDateTime();
            } else if (value instanceof Number ms) {
                return java.time.Instant.ofEpochMilli(ms.longValue()).atZone(java.time.ZoneId.systemDefault()).toLocalDateTime();
            } else if (value instanceof String s) {
                try {
                    return LocalDateTime.parse(s);
                } catch (Exception e) {
                    return LocalDateTime.parse(s, DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
                }
            }
        } else if (FieldType.LongField.name().equals(field.getFieldType())) {
            return Tools.toLong(value, null);
        } else if (FieldType.IntegerField.name().equals(field.getFieldType())) {
            return Tools.toInteger(value, null);
        } else if (FieldType.DoubleField.name().equals(field.getFieldType())) {
            return Tools.toDouble(value, null);
        } else if (FieldType.CurrencyField.name().equals(field.getFieldType())) {
            return Tools.toBigDecimal(value, null);
        } else if (FieldType.BooleanField.name().equals(field.getFieldType())) {
            return Tools.toBoolean(value, null);
        } else if (FieldType.ListStrField.name().equals(field.getFieldType())) {
            if (value instanceof List) {
                return value;
            } else if (value instanceof String s) {
                if (s.isEmpty()) {
                    return new ArrayList<String>();
                }
                return new ArrayList<>(Arrays.asList(s.split(",")));
            }
        }
        return value;
    }

    /**
     * Call the get method of the specified field of the specified object and get it value.
     *
     * @param obj      The specified object to get.
     * @param fieldKey The specified field name to get.
     * @return The value of the specified field of the specified object.
     */
    public static Object callGetter(Object obj, String fieldKey) {
        try {
            String methodName = "get" + fieldKey.substring(0, 1).toUpperCase() + fieldKey.substring(1);
            Method method = obj.getClass().getMethod(methodName);
            return method.invoke(obj);
        } catch (NoSuchMethodException | InvocationTargetException | IllegalAccessException e) {
            throw new RuntimeException(e);
        }
    }

    /**
     * Generate the simple name of the get method for the specified field.
     *
     * @param fieldKey The specified field name.
     * @return The simple name of the specified field's get method.
     */
    public static String fieldGetter(String fieldKey) {
        return "get" + fieldKey.substring(0, 1).toUpperCase() + fieldKey.substring(1);
    }

    /**
     * Generate the simple name of the set method for the specified field.
     *
     * @param fieldKey The specified field name.
     * @return The simple name of the specified field's set method.
     */
    public static String fieldSetter(String fieldKey) {
        return "set" + fieldKey.substring(0, 1).toUpperCase() + fieldKey.substring(1);
    }

    /**
     * Converts the specified field name to the form stored in the database.
     *
     * @param fieldKey The specified field name.
     * @return The field name in the form stored in the database for the scaffolding.
     */
    public static String sqlField(String fieldKey) {
        char[] cs = fieldKey.toCharArray();
        StringBuilder sb = new StringBuilder();
        for (var c : cs) {
            if (c >= 'A' && c <= 'Z') {
                sb.append('_');
                sb.append((char) (c + 32));
            } else {
                sb.append(c);
            }
        }
        return sb.toString();
    }


    public static <T extends Modddel> void callSetter(IReadOnlyField field, T newParam, Map param,
                                                       boolean isSqlMap)
            throws NoSuchMethodException, InvocationTargetException, IllegalAccessException, InstantiationException {

        var value = param.get(isSqlMap ? field.getSqlKey() : field.getKey());
        if (value == null) {
            return;
        }
        var fieldType = field.getFieldType();

        if(Tools.eq(fieldType, FieldType.StringField,
                FieldType.LongField,
                FieldType.IntegerField,
                FieldType.BooleanField,
                FieldType.DoubleField,
                FieldType.CurrencyField,
                FieldType.TimeField,
                FieldType.ListStrField
        )) {
            newParam.callSetter(field,value);

        }else if(FieldType.Many2One.name().equals(fieldType) || FieldType.One2One.name().equals(fieldType) || FieldType.ObjectField.name().equals(fieldType)) {
            var param2 = (Map<String, Object>) value;
            var value2 = Convertor.toModddel(field.getRefModel(),  param2);
            newParam.callSetter(field, value2);

        } else if (Tools.eq(fieldType, FieldType.ListField, FieldType.One2Many, FieldType.Many2Many)) {
            var param2s = (List<Map<String, Object>>) value;
            var value2s = Convertor.toModddelList(field.getRefModel(), param2s);
            newParam.callSetter(field, value2s);

        } else {
            throw new UnsupportedFieldException("识别不了的字段:" + fieldType);
        }


    }

    /**
     * Obtain the type of the element in the List field.
     *
     * @param field The field object to analysis. The field object type must be List.
     * @return If the field is passed from the parent type, the generic type may not be passed.
     * At this time, it is still in the form of T,U,V, etc.
     * So we judge that if the length of the final parsed type name is 1, it means that the parsing failed,
     * and we return null. Else return the class object of the List element.
     */
    public static Class getListFieldClazz(Field field) {
        var gts = field.getGenericType();
        ParameterizedType pType = (ParameterizedType) gts;
        var itemType = pType.getActualTypeArguments()[0];
        if (itemType.toString().length() == 1) {
            System.out.println("类型还没传递，无法判断泛型类型,field:" + field + ",泛型" + itemType);
            return null;
        }
        var clazz = (Class) itemType;
        return clazz;
    }

    public static Method resolveHttpMethod(Class clazz, String methodCode, RequestMethod httpMethod) {
        Method method = null;
        WebInterface anno = null;
        String camelMethodCode = Tools.kebabToCamel(methodCode);
        for (var m : clazz.getMethods()) {
            if (m.getParameterCount() > 1) {
                continue;
            }
            if (!m.getName().equals(camelMethodCode)) {
                continue;
            }
            anno = m.getAnnotation(WebInterface.class);
            if (anno == null) {
                continue;
            }
            if (!Tools.eq(httpMethod, anno.method())) {
                continue;
            }
            if (method != null) {
                throw new ConfigException("请求Http方法出错,怀疑您在模型中定义不止一个该方法");
            }
            method = m;
        }
        if (method == null || anno == null) {
            throw new ConfigException("接口未定义，请检查要映射的方法是否：1,@WebInterface注解？2，方法名转小写中划线后和URL一致；3，public申明？4，参数不超过一个");
        }
        return method;
    }

    public static String reflectRespDesc() {
        StackTraceElement[] stack = Thread.currentThread().getStackTrace();
        // stack[0] = getStackTrace
        // stack[1] = reflectRespDesc
        // stack[2] = 调用者方法
        StackTraceElement caller = stack[2];
        try {
            Class<?> clazz = Class.forName(caller.getClassName());
            for (Method method : clazz.getDeclaredMethods()) {
                if (method.getName().equals(caller.getMethodName())) {
                    WebInterface annotation = method.getAnnotation(WebInterface.class);
                    if (annotation != null) {
                        return annotation.respDesc();
                    }
                }
            }
        } catch (ClassNotFoundException e) {
            throw new RuntimeException("无法获取调用者类信息", e);
        }
        return "";
    }

    /**
     * 深拷贝模型定义并按当前请求语言翻译名称/备注/选项名（不修改原定义）。
     */
    public static IReadOnlyDefine copyAndTranslate(IReadOnlyDefine define) {

        var modelCode = define.getModelCode();
        var lang = ThreadLocalTools.getLang();

        ModddelDefine res = null;
        try {
            res = ((ModddelDefine) define).clone();
        } catch (CloneNotSupportedException e) {
            throw new RuntimeException(e);
        }
        res.setModelName(I18nEnv.translate(modelCode, null, lang, define.getModelName()));
        res.setMemo(I18nEnv.translate(modelCode, null, lang, define.getMemo()));

        var newFieldMap = new HashMap<String, ModddelField>();
        for (var f : define.getFieldMap().values()) {
            ModddelField field = null;
            try {
                field = ((ModddelField) f).clone();
            } catch (CloneNotSupportedException e) {
                throw new RuntimeException(e);
            }
            field.setName(I18nEnv.translate(modelCode, f.getKey(), lang, f.getName()));
            field.setMemo(I18nEnv.translate(modelCode, f.getKey(), lang, f.getMemo()));
            if (Boolean.TRUE.equals(field.getHasSelection()) && f.getSelections() != null) {
                var translated = new ArrayList<SelectionItem>();
                for (var s : f.getSelections()) {
                    translated.add(new SelectionItem(s.getValue(),
                            I18nEnv.translate(modelCode, f.getKey(), lang, s.getName())));
                }
                field.setSelections(translated);
            }
            newFieldMap.put(f.getKey(), field);
        }
        res.setFieldMap(newFieldMap);
        return res;
    }

}
