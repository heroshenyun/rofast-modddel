package com.rofast.boot.env;

import com.rofast.boot.common.anno.*;
import com.rofast.boot.common.anno.field.StringField;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.core.db.DbModddel;
import com.rofast.boot.core.db.DbModddelWithRedis;
import com.rofast.boot.core.memory.DoubleLevelLocalModddel;
import com.rofast.boot.modddels.env.support.FieldType;
import com.rofast.boot.modddels.env.support.IdSource;
import com.rofast.boot.modddels.env.support.ModddelType;
import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.common.exceptions.ConfigException;
import com.rofast.boot.common.exceptions.SystemException;
import com.rofast.boot.i18n.I18nEnv;
import com.rofast.boot.env.support.IModddelEnvironment;
import com.rofast.boot.modddels.env.interfaze.IReadOnlyDefine;
import com.rofast.boot.modddels.env.ModddelDefine;
import com.rofast.boot.modddels.env.ModddelField;
import com.rofast.boot.modddels.env.support.StorageType;
import com.rofast.boot.repository.DbRepository;
import com.rofast.boot.repository.MemoryRepository;
import com.rofast.boot.repository.RedisClient;
import com.rofast.boot.tools.Convertor;
import com.rofast.boot.tools.InjectTools;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.tools.Tools;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;


@Log4j2
@Service
@SuppressWarnings({"rawtypes", "unused", "unchecked"})
public class ModddelEnvironment implements IModddelEnvironment {

    @Autowired
    private DbRepository dbRepository;

    @Autowired
    private RedisClient redisClient;

    private static final MemoryRepository memoryRepository = new MemoryRepository();


    private static final Map<String, ModddelDefine> modelMap = new ConcurrentHashMap<>();
    private static final Map<Class, String> interfaceMap = new ConcurrentHashMap<>();
    private static final Map<String, Integer> initSortMap = new ConcurrentHashMap<>();
    private static final AtomicInteger initCounter = new AtomicInteger(0);

    private static volatile boolean ready = false;

    private static int entityCount = 0;
    private static int valueObjectCount = 0;
    private static long startTime;

    public static void recordStartTime() {
        startTime = System.currentTimeMillis();
    }

    public static void setInitSort(String modelCode, int sort) {
        initSortMap.put(modelCode, sort);
    }

    @Override
    public void runAfterRegister() {
        log.info(">>>>>>>>>>>>>>>>>>>>>modddel环境初始化完成，开始执行runAfterRegister>>>>>>");
        var sortedModelCodes = initSortMap.entrySet().stream()
                .filter(e -> modelMap.containsKey(e.getKey()))
                .sorted(Map.Entry.comparingByValue())
                .map(Map.Entry::getKey)
                .toList();
        for (var modelCode : sortedModelCodes) {
            this.env(modelCode).runAfterRegister();
        }
        log.info(">>>>>>>>>>>>>>>>>>>>>modddel环境runAfterRegister执行完成>>>>>>");
    }


    public static IReadOnlyDefine gainModel(String modelCode) {
        return modelMap.get(modelCode);
    }

    public static List<IReadOnlyDefine> gainAll() {
        return new ArrayList<>(modelMap.values());
    }


    public static boolean hasRegister(String modelCode) {
        return modelMap.containsKey(modelCode);
    }


    public static boolean hasRegister(Class<?> clazz) {
        return modelMap.containsKey(getModelCode(clazz));
    }


    public MemoryRepository getMemoryRepository() {
        return memoryRepository;
    }


    public DbRepository getDbRepository() {
        return dbRepository;
    }


    public RedisClient getRedisClient() {
        return redisClient;
    }

    @Override
    public <T extends Modddel> void register(Class<T> clazz) {
        var domain = clazz.getAnnotation(DomainEntity.class);
        var valueObject = clazz.getAnnotation(ValueObject.class);
        var logicDelete  = clazz.getAnnotation(LogicDelete.class);
        var tenant = clazz.getAnnotation(Tenant.class);
        var comment = clazz.getAnnotation(Comment.class);
        var memo = comment == null ? null :comment.value();
        var excel = clazz.getAnnotation(ModddelExcel.class);

        if(domain == null && valueObject == null || domain != null && valueObject != null) {
            throw new ConfigException("只有使用@DomainEntity或者@ValueObject注解的类才能向modddel环境注册,"+clazz.getName());
        }
        try {
            clazz.getConstructor();
        } catch (Exception e) {
            throw new ConfigException("Modddel要求所有模型必须有无参构造方法，出错类：" + clazz);
        }

        var fs = InjectTools.getAllField(clazz);
        var define = new ModddelDefine();
        //解析公共部分
        var isDomain = domain != null;
        String code = isDomain ? domain.code() : valueObject.code();
        if (!code.matches("^[a-z][a-z0-9]*(-[a-z0-9]+)*$")) {
            throw new ConfigException("@DomainEntity.code必须是全小写+中划线格式，例如'user-info'，当前值：" + code);
        }
        define.setModelCode(code);
        define.setModelName(isDomain? domain.name() : valueObject.name());
        define.setType(isDomain? ModddelType.ENTITY.name() : ModddelType.VALUE_OBJECT.name());
        if (isDomain) {
            define.setStorage(resolveStorage(clazz));
        } else {
            define.setStorage(StorageType.NONE.name());
        }
        define.setMemo(memo);

        //解析其余值
        if(isDomain) {
            //domain的ID放在此处解析
            parseId(define, fs);
            //其他字段
            define.setSort(domain.sort());
            define.setCategoryKey(domain.categoryKey());
            // 只有 DbModddel 系列模型才支持逻辑删除（才有 delAt 字段）
            boolean isDbModel = InjectTools.hasExtend(clazz, DbModddel.class);
            define.setLogicDelete(isDbModel && (logicDelete == null || logicDelete.value()));
            define.setTenantIsolated(resolveTenantIsolated(tenant));
            define.setLevel(1);
            define.setMemo(memo);
            String table = domain.table();
            define.setTable(Tools.isEmpty(table) ? ("t_" + code.replace('-', '_')) : table);
            if(InjectTools.hasExtend(clazz, DoubleLevelLocalModddel.class)) {
                define.setLevel(2);
            }
            entityCount++;
            log.info("[实体] 注册:{}, 名称:{}, 表:{}, ID策略:{}", define.getModelCode(), define.getModelName(), define.getTable(), define.getIdFrom());
        } else {
            valueObjectCount++;
            log.info("[值对象] 注册:{}, modelCode:{}", define.getModelCode(), define.getModelName());
        }

        if(excel != null) {
            define.setExcelSheetName(excel.sheetName());
            define.setExcelTitleRow(excel.titleRow());
            define.setExcelBatchCount(excel.sheetBatch());
            define.setExcelErrorCount(excel.errorCounts());
        }

        for (int i = 0; i < fs.size(); i++) {
            var f = fs.get(i);
            if (! define.getLogicDelete() && "delAt".equals(f.getName())) {
                continue;
            }
            if (! Boolean.TRUE.equals(define.getTenantIsolated()) && "tntId".equals(f.getName())) {
                continue;
            }
            if(domain != null && Modddel.ID.equals(f.getName())) {
                //domain的id单独解析，valueObject的id只是普通字段
                continue;
            }

            var neverUpdateAnno = f.getDeclaredAnnotation(NeverUpdate.class);
            boolean neverUpdate = neverUpdateAnno != null;
            var fCommentAnno = f.getDeclaredAnnotation(Comment.class);
            var fComment = fCommentAnno == null ? null : fCommentAnno.value();

            ModddelField mf = ModddelFieldBuilder.build(f, define, i, neverUpdate, fComment, clazz);

            if (mf == null) {
                continue;
            }
            if (mf.getKey().equals(Modddel.ID)) {
                mf.setNeverUpdate(true);
            }

            if (f.getDeclaredAnnotation(DbIndex.class) != null) {
                String ft = mf.getFieldType();
                if (FieldType.Many2One.name().equals(ft)
                        || FieldType.One2Many.name().equals(ft)
                        || FieldType.One2One.name().equals(ft)
                        || FieldType.Many2Many.name().equals(ft)) {
                    log.warn("@DbIndex不可用于关系型字段[" + mf.getKey() + "],model:" + define.getModelCode()
                            + ",请直接加在refKey对应的普通字段上");
                } else if (FieldType.ListField.name().equals(ft)) {
                    log.warn("@DbIndex不可用于ListField[" + mf.getKey() + "],model:" + define.getModelCode()
                            + ",ListField没有对应的数据库列");
                } else if (FieldType.ObjectField.name().equals(ft)) {
                    log.warn("@DbIndex不可用于ObjectField[" + mf.getKey() + "],model:" + define.getModelCode()
                            + ",ObjectField没有对应的数据库列");
                } else if (FieldType.BooleanField.name().equals(ft)) {
                    log.warn("@DbIndex用于BooleanField[" + mf.getKey() + "],model:" + define.getModelCode()
                            + ",布尔字段区分度太低,建索引无实际意义");
                } else {
                    var dbIndexAnno = f.getDeclaredAnnotation(DbIndex.class);
                    mf.setDbIndex(true);
                    if (dbIndexAnno.unique()) {
                        mf.setUnique(true);
                    }
                    if (FieldType.StringField.name().equals(mf.getFieldType())) {
                        Integer len = mf.getLength();
                        if (len == null || len == 255) {
                            mf.setLength(64);
                        } else if (len > 64) {
                            throw new ConfigException("字段[" + mf.getKey() + "]的长度不能超过64,因为需要加索引，不推荐太长");
                        }
                    }
                }
            }

            define.getFieldMap().put(mf.getKey(), mf);
            if(Tools.eq(mf.getFieldType(), FieldType.BooleanField, FieldType.DoubleField, FieldType.CurrencyField,
                    FieldType.IntegerField, FieldType.LongField, FieldType.StringField, FieldType.TimeField, FieldType.ListStrField
                    , FieldType.ListField, FieldType.ObjectField)
                    && !"delAt".equals(mf.getKey()) && !"tntId".equals(mf.getKey())) {
                define.getDefaultFields().add(mf.getKey());
            }
            if (FieldType.VectorField.name().equals(mf.getFieldType())) {
                define.getVectorFields().add(mf.getKey());
            }
        }



        for (var field : define.getFieldMap().values()) {
            if (FieldType.One2One.name().equals(field.getFieldType()) && Boolean.TRUE.equals(field.getOwning())) {
                var refField = define.getFieldMap().get(field.getRefKey());
                if (refField != null) {
                    refField.setUnique(true);
                }
            }

            if (FieldType.VectorField.name().equals(field.getFieldType())) {
                var refKey = field.getRefKey();
                if (Tools.isEmpty(refKey)) {
                    throw new ConfigException("向量字段[" + define.getModelCode() + "." + field.getKey()
                            + "]必须指定refKey");
                }
                var sourceField = define.getFieldMap().get(refKey);
                if (sourceField == null) {
                    throw new ConfigException("向量字段[" + define.getModelCode() + "." + field.getKey()
                            + "]的refKey[" + refKey + "]找不到对应的源字段");
                }
                if (!Boolean.TRUE.equals(sourceField.getNotEmpty())) {
                    throw new ConfigException("向量字段[" + define.getModelCode() + "." + field.getKey()
                            + "]引用的源字段[" + refKey + "]必须声明notEmpty=true，"
                            + "因为向量索引要求源字段和向量字段均不允许为空");
                }
            }
            ModddelField targetField = null;
            if (FieldType.Many2One.name().equals(field.getFieldType())
                    || (FieldType.One2One.name().equals(field.getFieldType()) && Boolean.TRUE.equals(field.getOwning()))) {
                targetField = (ModddelField) define.getFieldMap().get(field.getRefKey());
            } else if (field.getKey().endsWith("Id")) {
                targetField = (ModddelField) define.getFieldMap().get(field.getKey());
            }
            if (targetField != null && FieldType.StringField.name().equals(targetField.getFieldType())) {
                Integer len = targetField.getLength();
                if (len == null || len == 255) {
                    targetField.setLength(64);
                } else if (len != 64) {
                    throw new ConfigException("字段[" + define.getModelCode() + "." + targetField.getKey()
                            + "]作为外键或Id字段，长度只允许64，当前为" + len);
                }
            }
        }

        if (modelMap.containsKey(define.getModelCode())) {
            throw new ConfigException(
                    "不允许添加模型两次,系统怀疑您将两个模型定义了相同的modelCode:" + define.getModelCode()
            );
        }
        define.setDefaultFields(Collections.unmodifiableList(define.getDefaultFields()));
        define.setVectorFields(Collections.unmodifiableList(define.getVectorFields()));
        define.setFieldMap(Collections.unmodifiableMap(define.getFieldMap()));
        for (var field : define.getFieldMap().values()) {
            ((ModddelField) field).registerGetterSetter(clazz);
        }
        modelMap.put(define.getModelCode(), define);
        initSortMap.putIfAbsent(define.getModelCode(), initCounter.getAndIncrement());
        Convertor.registerClazz(define.getModelCode(), clazz);
        addInterfaceMap(clazz);
        I18nEnv.parseModddel(define, clazz);
    }

    private void parseId(ModddelDefine define, List<Field> fs) {
        Field idField = null;
        Id idAnno = null;
        for (var f : fs) {
            if (Modddel.ID.equals(f.getName())) {
                idField = f;
                idAnno = f.getDeclaredAnnotation(Id.class);
                break;
            }
        }

        if (idField == null || !idField.getType().equals(String.class)) {
            throw new ConfigException("模型必须声明String类型的id字段, 出错类:" + fs.getClass().getName());
        }
        if (idAnno == null ) {
            throw new ConfigException("模型的id字段必须使用@Id注解, 出错类:" + fs.getClass().getName());
        }
        if (idField.getDeclaredAnnotation(StringField.class) != null) {
            log.info("[값 객체] 注册:{}, modelCode:{}", define.getModelCode(), define.getModelName());
        }
        define.setIdFrom(idAnno.from().name());
        define.setIdStep(idAnno.step());
        define.setIdPrefix(idAnno.prefix());
        define.setIdKeepPrefix(idAnno.keepPrefix());
        define.setIdPadLength(idAnno.padLength());

        var idCommentAnno = idField.getDeclaredAnnotation(Comment.class);
        var idComment = idCommentAnno == null ? null : idCommentAnno.value();
        boolean idAutoGenerated = !IdSource.EXTERNAL.equals(idAnno.from());
        ModddelField idMf = new ModddelField(FieldType.StringField, Modddel.ID, idAnno.name(), true, -1, true, idComment);
        idMf.setClazz(String.class);
        idMf.setLength(64);
        idMf.setUnique(true);
        idMf.setUseDefault(idAutoGenerated);
        define.getFieldMap().put(Modddel.ID, idMf);
        define.getDefaultFields().add(Modddel.ID);
        
        // 自动添加 tntId 字段定义（如果全局多租户已启用的话）
        if (Boolean.TRUE.equals(resolveTenantIsolated(null))) {
            if (!define.getFieldMap().containsKey("tntId")) {
                ModddelField tntIdMf = new ModddelField(FieldType.StringField, "tntId", "租户ID", false, -1, true, "내부 유지, 프레임워크가 자동으로 테넌트 컨텍스트에서 주입");
                tntIdMf.setClazz(String.class);
                tntIdMf.setLength(64);
                tntIdMf.setNeverUpdate(true);
                define.getFieldMap().put("tntId", tntIdMf);
            }
        }
    }

    private Boolean resolveTenantIsolated(Tenant tenant) {
        boolean globalEnabled = "true".equalsIgnoreCase(SpringUtils.getProperty("modddels.tenant.enabled"));
        if (!globalEnabled) {
            return false;
        }
        return tenant == null || tenant.value();
    }

    private <T extends Modddel> void addInterfaceMap(Class<T> clazz) {
        var modelCode = getModelCode(clazz);
        var interfazes = clazz.getInterfaces();
        for (var face : interfazes) {
            var anno = face.getAnnotation(ModddelInterface.class);
            if (anno == null) {
                continue;
            }
            var existCode = interfaceMap.get(face);
            if (existCode != null) {
                throw new BusinessException(
                        "@ModddelInterface注解의 인터페이스只能被一个 클래스 구현, 인터페이스:" + face + ", 구현1:" + existCode + ", 구현2:" +
                                modelCode
                );
            }
            interfaceMap.put(face, modelCode);
        }
    }

    public void selfCheck() {
        ModddelSelfChecker.selfCheck(modelMap);
    }

    public void logRegisterSummary() {
        long elapsedSeconds = System.currentTimeMillis() - startTime;
        log.info("===== Modddel 注册完成 =====");
        log.info("实体: {}个, 值对象: {}个, 总计: {}个", entityCount, valueObjectCount, entityCount + valueObjectCount);
        log.info("总耗时: {} 秒", elapsedSeconds);
        log.info("================================");
    }

    public void freezeAll() {
        for (var define : modelMap.values()) {
            define.freeze();
        }
    }

    public static String getModelCode(Class<?> clazz) {
        var domain = clazz.getAnnotation(DomainEntity.class);
        if (domain != null) {
            return domain.code();
        }
        var valueObject = clazz.getAnnotation(ValueObject.class);
        if (valueObject != null) {
            return valueObject.code();
        }
        throw new ConfigException("Modddel 模型必须使用 @DomainEntity 或 @ValueObject 注解。" + clazz.getName());
    }


    public void markReady() {
        log.info("=========================Modddel 环境已就绪，可以调用接口。===============================");
        ready = true;
    }

    public void markNotReady() {
        log.info("=========================Modddel 环境未就绪，请稍后再试。===============================");
        ready = false;
    }

    public static boolean hasReady() {
        return ready;
    }

    @Override
    public <T extends Modddel> T env(Class<T> clazz) {
        return (T) env(getModelCode(clazz));
    }

    @Override
    public Modddel env(String modelCode) {
        var instance = Convertor.createInstance(modelCode);
        if (instance == null) {
            throw new SystemException("找不到 modelCode 对应的类，该模型可能尚未注册：" + modelCode);
        }
        instance.configEnvironment(this);
        return instance;
    }

    @Override
    public <T> T envImpl(Class<T> clazz) {
        var modelCode = interfaceMap.get(clazz);
        if (modelCode == null) {
            throw new SystemException(
                    "通过接口获取模型类失败。可能原因：1. 接口缺少 @ModddelInterface 注解 2. 对应的实现类未注册，接口：" +
                            clazz
            );
        }
        return (T) env(modelCode);
    }

    @Override
    public <T> T envImplOrNull(Class<T> clazz) {
        var modelCode = interfaceMap.get(clazz);
        if (modelCode == null) {
            return null;
        }
        return (T) env(modelCode);
    }

    /**
     * 查询 @ModddelInterface 接口当前注册的实现模型 code，未注册返回 null。
     * 供无法注入环境 Bean 的静态解析入口使用（如 SqlDialectResolver）。
     */
    public static String gainInterfaceModelCode(Class<?> clazz) {
        return interfaceMap.get(clazz);
    }

    @Override
    public void useI18n(String... languages) {
        for (var language : languages) {
            I18nEnv.addLanguage(language);
        }
    }

    private String resolveStorage(Class<? extends Modddel> clazz) {
        if (InjectTools.hasExtend(clazz, DbModddelWithRedis.class)) {
            return StorageType.DB_AND_REDIS.name();
        } else if (InjectTools.hasExtend(clazz, DbModddel.class)) {
            return StorageType.DB.name();
        } else {
            return StorageType.NONE.name();
        }
    }
}
