package com.rofast.boot.common.anno;

import com.rofast.boot.modddels.http.support.AuthOption;

import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * 接口权限校验类型
 */
@Retention(RetentionPolicy.RUNTIME)
@Target({ElementType.TYPE})
public @interface Authorize {

    /**
     *
     * @return 内置新增接口
     */
    AuthOption insert() default AuthOption.LOGIN;

    /**
     *
     * @return 内置更新接口
     */
    AuthOption update() default AuthOption.LOGIN;

    /**
     *
     * @return 内置删除接口
     */
    AuthOption delete() default AuthOption.LOGIN;

    /**
     *
     * @return 内置按照ID获取接口
     */
    AuthOption gain() default AuthOption.LOGIN;

    /**
     *
     * @return 内置 selectList,select,selectPage 三个接口
     */
    AuthOption query() default AuthOption.LOGIN;

    /**
     *
     * @return 内置的excel导出，模板导出接口
     */
    AuthOption excelImport() default AuthOption.LOGIN;

    /**
     *
     * @return 内置excel导入，测试表头，测试数据三个接口
     */
    AuthOption excelExport() default AuthOption.LOGIN;

    /**
     *
     * @return 内置的 modddels结构查询接口 ddl生成接口 api查询接口 all-service-api对外输出文档接口
     */
    AuthOption structure() default AuthOption.LOGIN;


}
