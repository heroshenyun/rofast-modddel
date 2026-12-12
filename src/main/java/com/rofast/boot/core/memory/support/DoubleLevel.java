package com.rofast.boot.core.memory.support;

/**
 * 双层模型的 删除/按照ID获取 两个接口必须调用withCategory从而获取分类键
 * @param <T>
 */
public interface DoubleLevel<T> {

    /**
     * 辅助双层结构的模型传值
     * @param categoryKey 分类键
     * @return 自身对象
     */
    T withCategory(String categoryKey) ;

    String gainCategory();
    String gainCategoryFieldKey();

}
