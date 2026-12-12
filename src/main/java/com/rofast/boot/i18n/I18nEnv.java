package com.rofast.boot.i18n;

import com.rofast.boot.core.Modddel;
import com.rofast.boot.common.anno.I18n;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.modddels.env.ModddelDefine;
import com.rofast.boot.tools.Tools;
import org.springframework.core.io.ClassPathResource;
import org.yaml.snakeyaml.Yaml;

import java.io.IOException;
import java.util.*;

/**
 * 多语言功能的实现类。
 * <br/>
 * 本类提供了多个与多语言功能相关的方法，
 * 用户可以直接调用这些方法来实现多语言转换的功能。
 * <br/>
 * 例如：
 * <pre>
 *     {@code
 *     I18nEnv.generateContent(language)
 *     }
 * </pre>
 */
@SuppressWarnings({"unchecked", "unused", "rawtypes"})
public class I18nEnv {

    /**
     * 该字段是一个字典，用于存储各种语言的翻译内容。
     * <br/>
     * 结构含义如下：
     * <pre>
     *     {@code
     *     Map      < String  , Map<   String  ,                      String      >       >
     *                  |                 |                             |
     *               语言名称       根据源文本生成的存储键           翻译结果
     *     }
     * </pre>
     */
    private static final Map<String, Map<String, String>> library = new HashMap<>();

    /**
     * 该字段表示所有可转换的语言。
     */
    private static final Set<String> languages = new HashSet<>();

    /**
     * 将指定内容翻译为指定语言。
     *
     * @param modelCode     待翻译内容所属模型的编码。
     * @param methodOrField 待翻译内容所属方法或字段的名称。
     * @param language      所需的目标语言。
     * @param msgId         需要翻译的内容。
     * @return 翻译结果。
     */
    public static String translate(String modelCode, String methodOrField, String language, String msgId) {
        if (Tools.anyEmpty(modelCode, language, msgId)) {
            return msgId;
        }
        var lib = library.get(language);
        if (lib == null) {
            return msgId;
        }
        var key = genKey(modelCode, methodOrField, msgId);
        var trans = lib.get(key);
        if (!Tools.isEmpty(trans)) {
            return trans;
        }
        var key2 = genKey(modelCode, null, msgId);
        trans = lib.get(key2);
        if (!Tools.isEmpty(trans)) {
            return trans;
        }

        return msgId;
    }

    /**
     * 向字典中添加翻译内容。
     *
     * @param modelCode     待翻译内容所属模型的编码。
     * @param methodOrField 待翻译内容所属方法或字段的名称。
     * @param language      翻译的语言类型。
     * @param msgId         需要翻译的内容。
     * @param trans         翻译结果。
     */
    public static void addTranslate(String modelCode, String methodOrField, String language, String msgId,
                                    String trans) {
        if (Tools.anyEmpty(modelCode, language, msgId) || trans == null) {
            return;
        }
        var lib = library.computeIfAbsent(language, k -> new HashMap<>());
        var key = genKey(modelCode, methodOrField, msgId);
        lib.put(key, trans);
    }

    /**
     * 向字典中添加翻译内容。
     *
     * @param language 翻译的语言类型。
     * @param key      翻译的存储键。根据此键可以获取对应键的翻译内容。
     * @param trans    翻译结果。
     */
    public static void addTranslate(String language, String key, String trans) {
        var lib = library.computeIfAbsent(language, k -> new HashMap<>());
        lib.put(key, trans);
    }

    /**
     * 根据原始文本生成存储键。
     *
     * @param modelCode     待翻译内容所属模型的编码。
     * @param methodOrField 待翻译内容所属方法或字段的名称。
     * @param msgId         需要翻译的内容。
     * @return 根据原始文本生成的存储键。
     */
    public static String genKey(String modelCode, String methodOrField, String msgId) {
        methodOrField = Tools.isEmpty(methodOrField) ? "class" : methodOrField;
        return modelCode + "#" + methodOrField + "#" + msgId;
    }

    /**
     * 从文件中加载多语言字典。
     *
     * @param language 待加载的语言。
     * @param path     待加载语言对应的翻译文件路径。
     */
    public static void addTranslateFile(String language, String path) {
        var resource = new ClassPathResource(path);
        if (!resource.exists()) {
            throw new IllegalArgumentException("i18n翻译文件不存在: " + path);
        }

        Yaml yaml = new Yaml();
        try {
            Map content = yaml.load(resource.getInputStream());
            if (content == null) {
                throw new IllegalArgumentException("i18n翻译文件内容为空: " + path);
            }
            var i18n = (List<Map<String, String>>) content.get("i18n");
            if (i18n == null) {
                throw new IllegalArgumentException("i18n翻译文件中缺少'i18n'节点: " + path);
            }
            for (int idx = 0; idx < i18n.size(); idx++) {
                var item = i18n.get(idx);
                var p = item.get("path");
                var m = item.get("msgId");
                var t = item.get("trans");
                if (Tools.anyEmpty(p, m)) {
                    throw new IllegalArgumentException(
                            "i18n翻译文件第" + (idx + 1) + "条缺少'path'或'msgId'字段: " + path);
                }
                addTranslate(language, p + "#" + m, t == null ? "" : t);
            }
        } catch (IllegalArgumentException e) {
            throw e;
        } catch (IOException e) {
            throw new RuntimeException("i18n翻译文件读取失败: " + path, e);
        }
    }

    /**
     * 生成翻译文件的内容模板。
     * <br/>
     * 此方法可以根据当前 {@code library} 字段中的内容，
     * 生成指定内容的翻译文件内容模板。
     *
     * @param language 需要生成字典的语言。
     * @return 翻译文件的内容模板。
     */
    public static String generateContent(String language) {
        var lib = library.computeIfAbsent(language, k -> new HashMap<>());
        var list = lib.entrySet().stream().sorted((a, b) -> a.getKey().compareTo(b.getKey())).toList();
        var sb = new StringBuilder("i18n:\n");
        for (var i : list) {
            var keys = i.getKey().split("#", 3);
            sb.append("  - path: ").append(keys[0]).append("#").append(keys[1]).append("\n");
            sb.append("    msgId: \"").append(keys[2]).append("\"\n");
            sb.append("    trans: \"").append(i.getValue()).append("\"\n");
        }
        return sb.toString();
    }

//    public static void main(String[] args) {
//        addTranslateFile("cn", "i18n/i18n_cn.yml");
//        var t = I18nEnv.translate("com.a.b.c", "helloMethod", "cn", "你好，世界2");
//        System.out.println(t);
//        System.out.println(generateContent("cn"));
//    }

    /**
     * 将模型上需要翻译的内容存储到字典中。
     * <br/>
     * 模型字段名称、方法名称和类名称都必须被翻译。
     *
     * @param model 待处理的模型定义。
     * @param clazz 模型对应的类对象。
     * @param <T>   泛型类型。模型对应的类的名称。
     */
    public static <T extends Modddel> void parseModddel(ModddelDefine model, Class<T> clazz) {
        var modelCode = model.getModelCode();
        var i18n = clazz.getAnnotation(I18n.class);
        if (i18n != null) {
            var msgIds = i18n.value();
            for (var msgId : msgIds) {
                initAllLanguageTrans(modelCode, null, msgId);
            }
        }
        for (var field : model.getFieldMap().values()) {
            initAllLanguageTrans(modelCode, field.getKey(), field.getName());
            if(!Tools.isEmpty(field.getMemo())) {
                initAllLanguageTrans(modelCode, field.getKey(), field.getMemo());
            }
            if((FieldType.StringField.name().equals(field.getFieldType())
                    || FieldType.ListStrField.name().equals(field.getFieldType()))
                    && !Tools.isEmpty(field.getSelections())) {
                for(var sel : field.getSelections()) {
                    initAllLanguageTrans(modelCode, field.getKey(), sel.getName());
                }
            }
        }

        var methods = clazz.getDeclaredMethods();
        for (var method : methods) {
            var methodI18n = method.getAnnotation(I18n.class);
            if (methodI18n == null) {
                continue;
            }
            for (var msgId : methodI18n.value()) {
                initAllLanguageTrans(modelCode, method.getName(), msgId);
            }
        }
        initAllLanguageTrans(modelCode, null, model.getModelName());
        if(!Tools.isEmpty(model.getMemo())) {
            initAllLanguageTrans(modelCode, null, model.getMemo());
        }

    }

    /**
     * 将指定条目添加到所有已存在语言的字典中。
     *
     * @param modelCode     待翻译内容所属模型的编码。
     * @param methodOrField 待翻译内容所属方法或字段的名称。
     * @param msgId         需要翻译的内容。
     */
    public static void initAllLanguageTrans(String modelCode, String methodOrField, String msgId) {
        for (var language : languages) {
            addTranslate(modelCode, methodOrField, language, msgId, "");
        }
    }

    /**
     * 向语言集合中添加新语言。
     *
     * @param language 待添加的语言。
     */
    public static void addLanguage(String language) {
        languages.add(language);
    }


}
