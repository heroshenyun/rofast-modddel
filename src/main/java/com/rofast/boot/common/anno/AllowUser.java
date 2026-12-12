package com.rofast.boot.common.anno;



import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口用户类型限制
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE})
public @interface AllowUser {

    /**
     *
     * @return 内置新增接口
     */
    String[] insert() default "jwt";

    /**
     *
     * @return 内置更新接口
     */
    String[] update() default "jwt";

    /**
     *
     * @return 内置删除接口
     */
    String[] delete() default "jwt";

    /**
     *
     * @return 内置按照ID获取接口
     */
    String[] gain() default "jwt";

    /**
     *
     * @return 内置 selectList,select,selectPage 三个接口
     */
    String[] query() default "jwt";

    /**
     *
     * @return 内置的excel导出，模板导出接口
     */
    String[] excelImport() default "jwt";

    /**
     *
     * @return 内置excel导入，测试表头，测试数据三个接口
     */
    String[] excelExport() default "jwt";

    /**
     *
     * @return 内置的 modddels结构查询接口 ddl生成接口 api查询接口 all-service-api对外输出文档接口
     */
    String[] structure() default "jwt";


}
