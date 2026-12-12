# 配置详解

> 以下为 `application.yml` 中 modddels 体系的完整配置项（所有键均以 `modddels.` 为前缀）。

```yaml
modddels:
  # 服务名称,所有modddel体系生成的接口将会使用此服务名称作为URL前缀，例如配置为my-service则接口路径为/my-service/modddels/...
  service: my-service
  # 全局开关，是否校验
  auth: true
  # 多租户隔离开关（默认关闭，单租户项目无需开启）
  # 开启后：
  #   1. 所有模型自动注入 tenant_id 并进行租户数据隔离
  #   2. JWT颁发时自动携带 tnt(租户ID) claim
  #   3. 签名认证要求传入 X-Tenant-ID 请求头，并纳入签名原文
  # 可通过 @Tenant(false) 注解排除特定模型（如系统配置表）
  tenant:
    enabled: false
  # 生成jwt的时候的密钥
  jwt:
    user: admin  # 如需开放MCP接口，追加mcp类型（逗号分隔，如 admin,mcp）
    secret: your_secret  # 生产环境务必替换为强随机密钥
  #配置系统对接的第三方
  sign:
    # 对接码，多个则用逗号隔开
    partners: none
    # 系统密钥，多个则用逗号隔开
    secret: none
    # 超时时间，多个则用逗号隔开，秒
    expire-durations: 0
  # 雪花id配置
  snowflake:
    # 雪花id的workerid 保持-1，启动命令赋值，尤其是在多实例场景尤为重要
    worker-id: -1
    # redis 键值对保持长度
    lock-expire: 30
    # 刷新周期
    renew-period: 10
  # 消息队列配置
  mq:
    # 消息队列模式：NONE（禁用）/ SINGLE_INSTANCE（内存，仅单机）/ REDIS（跨实例）
    mode: SINGLE_INSTANCE
    # 阻塞消费超时（秒），仅对 consume(topic, consumer) 生效
    # BLPOP 阻塞等待消息，超时后检查锁定状态并重新阻塞
    # 多实例场景下，超时后的随机重排可均衡负载
    block-timeout: 30
  # WebSocket配置（实时双向通信）
  ws:
    enabled: false
    auth:
      # 允许建立WS连接的用户身份类型，逗号分隔（对应JWT的user类型或签名的partner）
      allow-users: jwt
  # 数据规则过滤配置（行级权限过滤）
  data-rule:
    enabled: false
    # 严格模式：开启后，无角色标识的请求将被拒绝（而非默认放行）
    # 适用于需要 sign 认证用户也参与角色权限管控的场景
    # 开启前请确保：
    #   1. JWT 用户的 token 中包含 rId(角色ID) claim
    #   2. Sign 用户的调用方在请求头中传递 Moddel-Role-ID
    # 内部调用（定时任务/MQ消费者）可通过设置 MODDDEL_SKIP_DATA_RULE 标识跳过检查
    strict-mode: false
  # IP频率限制配置（限制同一IP的访问频率）
  ip-frequency:
    enabled: false
  # 登录黑名单配置（限制特定用户/账号登录）
  black-list:
    enabled: false
  # 搜索收藏配置（用户收藏搜索条件，需数据库环境）
  favorite:
    enabled: false
  # 数据库结构一致性检查配置
  structure:
    # 是否检查已存在的表结构与模型定义是否一致（默认 true）
    # 设为 false 则跳过检查，表存在即直接通过
    check: true
    # 发现不一致时的策略：warn = 仅输出警告日志（默认）/ fail = 抛出异常终止程序启动
    mismatch-action: warn
  # 嵌入模型配置（全局唯一，通过@ModddelInterface加载）
  # 代码通过 SpringUtils.getProperty("modddels.embed.{property}") 读取
  # 支持所有兼容 OpenAI /v1/embeddings 协议的厂商，改 base-url 即可切换
  #   - OpenAI:     base-url: https://api.openai.com/v1
  #   - 通义千问:   base-url: https://dashscope.aliyuncs.com/compatible-mode/v1
  embed:
    enabled: false
    api-key: sk-xxx
    base-url: https://api.openai.com/v1
    model: text-embedding-3-small
    # 向量维度，必须与所选模型的输出维度一致（如 text-embedding-3-small=1536, bge-m3=1024）
    # 脚手架中的@VectorField未显式指定dimension时，将读取此值作为默认维度
    dimension: 1536
```
