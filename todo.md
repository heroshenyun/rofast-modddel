# rofast-modddel 开源待办

> 剥离工作（阶段〇基础清理 / 阶段一三大引擎 / 阶段二 Agent 族）与 SQL 方言收编均已完成，
> 过程细节存档于 doc/开源项目记录.md（已 gitignore，不随仓库发布）。
> 本清单只保留未完成项，完成即删。

---

## 开源发布

- [ ] 建立 GitHub 镜像仓（已定方案：手动双推，不用 Actions/PAT）：GitHub 建空仓 → `git remote add github …` → `git push github master --tags`；两边 README 互链，并回填主仓 README「托管」一节的镜像地址
- [ ] 验证 Maven Central 同步完成：repo1 直链可下载后，在干净项目里用坐标拉取一次确认可用（当前 PUBLISHING 中）
- [ ] CI：Gitee 为主→本地发布脚本优先（mvn test + deploy -P release）；可选 GitHub 镜像侧 Actions 跑测试；Gitee Go 视免费额度


## 架构技术债（SQL 收编后续）

- [ ] MultiQueryHandler modddel 化（B 方案，缓做，等真实需求驱动）：
  - @ModddelInterface 接口 + 单个 @ValueObject 实现（一接口一实现约束，V1/V2 作内部私有策略，hasNonDbCascade 分派一并收进）
  - 宿主从构造器字段改为方法参数；签名设计需解决 DbModddel.env/applyDataFilter 的类型耦合（唯一可能返工的设计点）
  - DbModddel 两套 lazy handler 字段与分派方法可删（~30 行）；Bootstrap 条件注册 + TestSupport 清缓存
  - 兼容风险：gainMultiQueryHandler() 是 protected、AbstractMultiQueryHandler 是 public，下游继承覆写属 breaking change，按 3.x 兼容口径掂量
- [ ] Polish.escapeQuote 治理（polish/support/Polish.java）：核对 PolishReader/语句拼装调用方后决定去留

## 数据规则潜在缺陷（特征测试实证，现状已锁定，待拍板修复）

- [ ] 占位符单引号转义不闭环：ModddelDataLineRule/ColumnRule.replacePlaceholders 用 dialect.escapeValue
  产出 SQL 风格双单引号（O''Brien），但 PolishReader 只认反斜杠转义、不做双单引号反解，
  导致含单引号的用户值（如 O'Brien 姓氏）永远查不中数据。
  实证：ModddelDataLineRuleTest.getDataFilter_singleQuoteInValue_sqlEscapedButNotUnescaped。
  修复方向：占位符替换改用 Polish 语法的反斜杠转义，或 PolishReader 支持 '' 反解（需评估存量语句兼容）。
- [ ] PolishExpression.execute 对 POJO 用 getDeclaredMethod 取 getter，继承字段（如 DbModddel 的
  delAt/crtAt）在内存求值时 NoSuchMethodException；applyPostFilter/列规则 test 对继承字段失效。
  实证：ModddelDataLineRuleTest.applyDataFilter_appendsRuleAndDelAtSentinel（改用 Map 求值绕开）。
  修复方向：改 getMethod 或沿类层级查找，需补继承字段内存求值回归测试。

## 功能待办

1. 全面支持多对多字段（`common/anno/field/Many2Many.java` 已存在，链路待完善）
2. 全面梳理级联表达式、级联字段，重构代码，更简洁高效
