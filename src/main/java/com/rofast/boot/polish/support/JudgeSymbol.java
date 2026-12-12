package com.rofast.boot.polish.support;

import com.rofast.boot.common.exceptions.ParamDisallowedException;

/**
 * This enumeration class is used to enumerate the operation symbols that use Polish expressions in the scaffolding system.
 */
public enum JudgeSymbol {
    /**
     * This enumeration value represents the meaning of the mathematical symbol {@code =}.
     */
    EQ,
    /**
     * This enumeration value represents the meaning of the mathematical symbol {@code !=}.
     */
    NOT_EQ,
    /**
     * This enumeration value represents the meaning of the mathematical symbol {@code >}.
     */
    GT,
    /**
     * This enumeration value represent the meaning of the mathematical symbol {@code >=}.
     */
    GTE,
    /**
     * This enumeration value represent the meaning of the mathematical symbol {@code <}.
     */
    LT,
    /**
     * This enumeration value represent the meaning of the mathematical symbol {@code <=}.
     */
    LTE,
    /**
     * This enumeration value represent the meaning of the keyword 'IN' in SQL language.
     */
    IN,
    /**
     * This enumeration value represent the meaning of the keyword 'NOT IN' in SQL language.
     */
    NOT_IN,
    /**
     * This enumeration value represent the meaning of the keyword 'LIKE' in SQL language.
     */
    LIKE,
    /**
     * This enumeration value represent the meaning of the keyword 'NOT LIKE' in SQL language.
     */
    NOT_LIKE,
    /**
     * This enumeration value represent the meaning of the keyword 'IS' in SQL language.
     */
    IS,
    /**
     * This enumeration value represent the meaning of the keyword 'IS NOT' in SQL language.
     */
    IS_NOT,
    /**
     * 向量相似度搜索操作符。在语法树中被替换为恒等式(1 eq 1)，实际搜索信息由SimilarQuery承载。
     */
    SIMILAR,
    /**
     * 逗号分隔字段包含某值。对应SQL: FIND_IN_SET(value, field)
     */
    HAS,
    /**
     * 逗号分隔字段不包含某值。对应SQL: NOT FIND_IN_SET(value, field)
     */
    NOT_HAS;

    public static String sqlSymbol(JudgeSymbol operator) {
        return switch (operator) {
            case EQ -> " = ";
            case NOT_EQ -> " != ";
            case GT -> " > ";
            case GTE -> " >= ";
            case LT -> " < ";
            case LTE -> " <= ";
            case LIKE -> " like ";
            case NOT_LIKE -> " not like ";
            case IN -> " in ";
            case NOT_IN -> " not in ";
            case IS -> " is ";
            case IS_NOT -> " is not ";
            case SIMILAR -> " = ";
            case HAS, NOT_HAS -> "";
            default -> throw new ParamDisallowedException("PolishExpression暂不支持的操作符:" + operator);
        };
    }

}
