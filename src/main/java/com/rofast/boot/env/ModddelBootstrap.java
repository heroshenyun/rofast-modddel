package com.rofast.boot.env;

import com.rofast.boot.modddels.data.*;
import com.rofast.boot.modddels.http.*;
import com.rofast.boot.modddels.view.support.ScheduleSummary;
import com.rofast.boot.modddels.ws.WsClients;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.common.anno.DomainEntity;
import com.rofast.boot.common.anno.ValueObject;
import com.rofast.boot.env.support.IModddelEnvironment;
import com.rofast.boot.modddels.config.ModddelDictImpl;
import com.rofast.boot.modddels.config.ModddelDictItem;
import com.rofast.boot.modddels.config.interfaze.ModddelDict;
import com.rofast.boot.modddels.db.DbStructure;
import com.rofast.boot.modddels.env.ModddelDefine;
import com.rofast.boot.modddels.env.ModddelField;
import com.rofast.boot.modddels.mq.MqMemoryImpl;
import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.modddels.mq.interfaze.ModddelMq;
import com.rofast.boot.modddels.data.interfaze.IdDbSegmentGenerator;
import com.rofast.boot.modddels.data.interfaze.IdRedisIncrGenerator;
import com.rofast.boot.modddels.data.interfaze.IdSnowflakeGenerator;
import com.rofast.boot.modddels.mq.MqRedisImpl;
import com.rofast.boot.job.SchedulerJobEngine;
import com.rofast.boot.job.ScheduledJob;
import com.rofast.boot.repository.RedisClient;
import com.rofast.boot.repository.ISqlDialect;
import com.rofast.boot.repository.MariaDialect;
import com.rofast.boot.modddels.embed.interfaze.EmbeddingModel;
import com.rofast.boot.modddels.embed.OpenAiEmbeddingModel;
import com.rofast.boot.tools.ClassTools;
import com.rofast.boot.tools.Convertor;
import com.rofast.boot.tools.SpringUtils;
import com.rofast.boot.modddels.view.QueryFavorite;
import lombok.extern.log4j.Log4j2;

import javax.sql.DataSource;
import java.util.ArrayList;
import java.util.List;

/**
 * This class implements the scanning of projects using this scaffold
 * and registers the models belonging to the scaffold system to the project environment.
 * This class provides a builder pattern for configuring the scanning and registration process.
 *
 */
@Log4j2
public class ModddelBootstrap {

    private ModddelBootstrap(){}

    private List<String> scanPacks = new ArrayList<>();

    private List<Class<? extends Modddel<?>>> registerClass  = new ArrayList<>();

    private List<Class<? extends Modddel<?>>> excludeClass = new ArrayList<>();

    private List<String> excludePacks = new ArrayList<>();

    private List<String> excludeModelCodes = new ArrayList<>();

    private List<ScheduledJob> scheduledJobs = new ArrayList<>();

    public static ModddelBootstrap build(){
        return new ModddelBootstrap();
    }


    public ModddelBootstrap scan(String packagePath) {
        scanPacks.add(packagePath);
        return this;
    }


    public <T extends Modddel<?>> ModddelBootstrap register(Class<T> clazz) {
        log.info("-----------加入待注册类列表，可以通过exclude排除：modddel register clazz:{}", clazz.getName());
        registerClass.add(clazz);
        return this;
    }


    public <T extends Modddel<?>> ModddelBootstrap exclude(Class<T> clazz) {
        log.info("-----------加入待排除类列表：modddel exclude clazz:{}", clazz.getName());
        excludeClass.add(clazz);
        return this;
    }


    public ModddelBootstrap doNotScan(String packPath) {
        log.info("-----------加入待排除包列表：modddel doNotScan packPath:{}", packPath);
        excludePacks.add(packPath);
        return this;
    }


    public ModddelBootstrap exclude(String modelCode) {
        log.info("-----------加入待排除modelCode列表：modddel exclude modelCode:{}", modelCode);
        excludeModelCodes.add(modelCode);
        return this;
    }

    public ModddelBootstrap registerJob(ScheduledJob job) {
        log.info(">>>>>>>>>>>>>>>>>>>>>加入待注册任务列表：modddel registerJob job:{}", job.getClass().getName());
        scheduledJobs.add(job);
        return this;
    }

    public ModddelBootstrap setInitSort(String modelCode, int sort) {
        ModddelEnvironment.setInitSort(modelCode, sort);
        return this;
    }

    /**
     * 扫描注册时被@DomainEntity或@ValueObject修饰的类，约定必须是Modddel的子类，
     * 这里只做类型视图的转换，避免以原始类型（raw type）方式调用注册接口。
     * @param clazz 扫描到的模型类
     * @return 该类的Modddel子类型视图
     */
    @SuppressWarnings("unchecked")
    private static Class<? extends Modddel<?>> asModddelClass(Class<?> clazz) {
        return (Class<? extends Modddel<?>>) clazz;
    }

    /**
     * This method begins to register the model with the specified environment.
     * @param env The environment where the model is registered.
     */
    public void start(IModddelEnvironment env) {
        ModddelEnvironment.recordStartTime();

        //===== 第1层：基础设施（被其他组件依赖，必须最先注册） =====
        log.info(">>>>>>>>>>>>>>>>>>>>>modddel register 注册基础设施<<<<<<<<<<<<<<<<<<");
        //ID生成器
        if(env.envImplOrNull(IdSnowflakeGenerator.class) == null) {
            log.info("------------------modddel register 注册默认ID生成器 IdSnowflakeGeneratorImpl------------------");
            env.register(IdSnowflakeGeneratorImpl.class);
        }
        if(env.envImplOrNull(IdDbSegmentGenerator.class) == null) {
            if(SpringUtils.getApplicationContext().getBeanNamesForType(DataSource.class).length > 0) {
                log.info("------------------modddel register 注册默认ID生成器 IdDbSegmentGeneratorImpl------------------");
                env.register(IdDbSegmentGeneratorImpl.class);
            }
        }
        if(env.envImplOrNull(IdRedisIncrGenerator.class) == null) {
            if(SpringUtils.getApplicationContext().getBeanNamesForType(org.springframework.data.redis.core.RedisTemplate.class).length > 0) {
                log.info("------------------modddel register 注册默认ID生成器 IdRedisIncrGeneratorImpl------------------");
                env.register(IdRedisIncrGeneratorImpl.class);
            }
        }
        //SQL方言（被仓储/polish编译器/数据规则依赖，用户未注册自己的方言时注册默认MariaDB/MySQL方言）
        if(env.envImplOrNull(ISqlDialect.class) == null) {
            log.info("------------------modddel register 注册默认SQL方言 MariaDialect------------------");
            env.register(MariaDialect.class);
        }
        //mq（被DataRule、Dict、BlackList等依赖，必须在它们之前注册）
        if(env.envImplOrNull(ModddelMq.class) == null) {
            var mqMode = SpringUtils.getProperty("modddels.mq.mode");
            if(ModddelMq.MODE_REDIS.equalsIgnoreCase(mqMode)) {
                env.register(MqRedisImpl.class);
                setInitSort("modddel-mq-redis", -200);
            } else if(ModddelMq.MODE_SINGLE_INSTANCE.equalsIgnoreCase(mqMode)){
                env.register(MqMemoryImpl.class);
                setInitSort("modddel-mq-memory", -200);
            }
        }

        //===== 第2层：框架核心组件 =====
        log.info(">>>>>>>>>>>>>>>>>>>>>modddel register 注册框架依赖<<<<<<<<<<<<<<<<<<");
        this.register(ModddelDefine.class);
        this.register(ModddelField.class);
        this.register(ModddelApi.class);
        this.register(ModddelParam.class);
        this.register(IpFrequency.class);
        this.register(LoginBlackList.class);
        this.register(ModddelApiAccessRule.class);
        this.register(ModddelDataLineRule.class);
        this.register(ModddelDataColumnRule.class);
        this.register(ModddelAuth.class);
        this.register(DbStructure.class);
        this.register(ModddelDataPreparer.class);

        setInitSort("modddel-api-access-rule", 200);
        setInitSort("modddel-data-line-rule", 201);
        setInitSort("modddel-data-column-rule", 202);

        if("true".equalsIgnoreCase(SpringUtils.getProperty("modddels.ws.enabled"))) {
            this.register(WsClients.class);
        }

        // --- 用户手动注入---
        log.info(">>>>>>>>>>>>>>>>>>>>>modddel register 开始用户手动注入<<<<<<<<<<<<<<<<<<");
        for(Class<? extends Modddel<?>> clazz : registerClass) {
            if(excludeClass.contains(clazz)) {
                log.warn(">>>>>>>>>>>>>>>>>>>>>modddel register 因为定义了排除的类，所以排除了：class:{}>>>>>",  clazz.getName());
                continue;
            }
            env.register(clazz);
        }

        // ---- 扫描注册 -----
        log.info(">>>>>>>>>>>>>>>>>>>>>modddel register 开始扫描注册<<<<<<<<<<<<<<<<<<");
        var clazzes = new ArrayList<Class<?>>();
        for(var pack : scanPacks) {
            try {
                for(Class<?> clazz : ClassTools.getList(pack)) {
                    clazzes.add(clazz);
                }
            } catch (Exception e) {
                log.error("扫描包出错，将会停止服务", e);
                System.exit(0);
            }
        }
        for(var clazz : clazzes) {
            var domain = (DomainEntity)clazz.getAnnotation(DomainEntity.class);
            var vo = (ValueObject)clazz.getAnnotation(ValueObject.class);
            if(domain == null && vo == null) {
                continue;
            }
            var modelCode = domain == null ? vo.code() : domain.code();
            if(domain != null && vo != null) {
                throw new BusinessException(">>>>>modddel register error,一个类不同同时被@DomainEntity和@ValueObject注解修饰>>>>" + clazz.getName());
            }
            if(ClassTools.inPack(clazz.getPackageName(), excludePacks)) {
                log.warn(">>>>>>>>>>>>>>>>>>>>>modddel register 因为定义了不扫描包排除了类：code:{},class:{}>>>>>", modelCode,clazz.getName());
                continue;
            }
            if(excludeClass.contains(clazz)) {
                log.warn(">>>>>>>>>>>>>>>>>>>>>modddel register 因为定义了排除的类，所以排除了：code:{},class:{}>>>>>",  modelCode,clazz.getName());
                continue;
            }

            if(excludeModelCodes.contains(modelCode)) {
                log.warn(">>>>>>>>>>>>>>>>>>>>>modddel register 因为定义了需要排除的modelCode，所以排除了：code:{},class:{}>>>>>", modelCode,clazz.getName());
                continue;
            }
            env.register(asModddelClass(clazz));
        }

        //===== 第3层：可选引擎组件（依赖基础设施+核心组件） =====
        log.info(">>>>>>>>>>>>>>>>>>>>>modddel register 开始注册默认组件<<<<<<<<<<<<<<<<<<");
        //字典引擎
        if("true".equalsIgnoreCase(SpringUtils.getProperty("modddels.dict.enabled"))) {
            if(env.envImplOrNull(ModddelDict.class) == null) {
                if(SpringUtils.getApplicationContext().getBeanNamesForType(DataSource.class).length > 0) {
                    env.register(ModddelDictImpl.class);
                    env.register(ModddelDictItem.class);
                    //把初始化顺序往前设置，防止想用的时候用不上
                    setInitSort("modddel-dict", -2);
                    setInitSort("modddel-dict-item", -1);
                }
            }
        }

        //嵌入模型注册（向量字段已融入DB，不再需要独立向量库）
        if("true".equalsIgnoreCase(SpringUtils.getProperty("modddels.embed.enabled"))) {
            log.info(">>>>>>>>>>>>>>>>>>>>>modddel embed 嵌入模型已启用>>>>>>");
            if(env.envImplOrNull(EmbeddingModel.class) == null) {
                env.register(OpenAiEmbeddingModel.class);
                setInitSort("openai-embedding", -90);
            }
        }

        //IP频率限制开关
        if("true".equalsIgnoreCase(SpringUtils.getProperty("modddels.ip-frequency.enabled"))) {
            log.info(">>>>>>>>>>>>>>>>>>>>>modddel ip-frequency IP频率限制已启用>>>>>>");
        }

        //WebSocket开关
        if("true".equalsIgnoreCase(SpringUtils.getProperty("modddels.ws.enabled"))) {
            log.info(">>>>>>>>>>>>>>>>>>>>>modddel ws WebSocket已启用>>>>>>");
        }

        //黑名单开关
        if("true".equalsIgnoreCase(SpringUtils.getProperty("modddels.black-list.enabled"))) {
            log.info(">>>>>>>>>>>>>>>>>>>>>modddel black-list 登录黑名单已启用>>>>>>");
        }

        //数据规则开关
        if("true".equalsIgnoreCase(SpringUtils.getProperty("modddels.data-rule.enabled"))) {
            log.info(">>>>>>>>>>>>>>>>>>>>>modddel data-rule 数据规则过滤已启用>>>>>>");
        }

        //语义视图支持
        if("true".equalsIgnoreCase(SpringUtils.getProperty("modddels.view.support"))) {
            if(SpringUtils.getApplicationContext().getBeanNamesForType(DataSource.class).length > 0) {
                env.register(QueryFavorite.class);
                env.register(ScheduleSummary.class);
                setInitSort("query-favorite", -201);
                log.info(">>>>>>>>>>>>>>>>>>>>>modddel view 视图支持已启用>>>>>>");
            } else {
                log.warn(">>>>>>>>>>>>>>>>>>>>>modddel view 视图支持需要数据库环境，未找到DataSource>>>>>>");
            }
        }

        //定时任务调度器
        if(!scheduledJobs.isEmpty()) {
            var redisClient = SpringUtils.getBean(RedisClient.class);
            var scheduler = new SchedulerJobEngine(redisClient);
            for (var job : scheduledJobs) {
                scheduler.register(job);
            }
            scheduler.start();
            log.info(">>>>>>>>>>>>>>>>>>>>>modddel job-scheduler 定时任务调度器已启动，共{}个任务>>>>>>", scheduledJobs.size());
        }

        //集中解析API（必须在所有模型注册完成后，否则级联字段可能找不到关联模型）
        log.info(">>>>>>>>>>>>>>>>>>>>>modddel register 开始解析API<<<<<<<<<<<<<<<<<<");
        for (var define : ModddelEnvironment.gainAll()) {
            var inst = Convertor.createInstance(define.getModelCode());
            ModddelApi.parseApi(inst.getClass());
        }
        log.info(">>>>>>>>>>>>>>>>>>>>>modddel register API解析完成，共注册{}个接口<<<<<<<<<<<<<<<<<<", ModddelApi.getApiCount());

        //先校验配置、冻结元数据，再执行模型初始化（initData等需要调用callGetter/callSetter）
        if (env instanceof ModddelEnvironment modddelEnv) {
            modddelEnv.selfCheck();
            modddelEnv.freezeAll();
        }
        env.runAfterRegister();

        //字典加载（必须在runAfterRegister之后，字典模型已就绪）
        if("true".equalsIgnoreCase(SpringUtils.getProperty("modddels.dict.enabled"))) {
            var dictEngine = env.envImplOrNull(ModddelDict.class);
            if(dictEngine != null) {
                dictEngine.load(null);
            }
        }

        if (env instanceof ModddelEnvironment modddelEnv) {
            modddelEnv.logRegisterSummary();
            modddelEnv.markReady();
        }
    }





}
