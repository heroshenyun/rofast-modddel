package com.rofast.boot.polish.support;

/**
 * This enumeration class is used to represent the types of parameters when using Polish expressions.
 */
public enum ValueType {
    /**
     * This enumeration value indicate the parameter value is string which represents a list of strings and included in
     * the wildcard, that is, the parameter value needs to be replaced later.
     * eg: '${a}' -> parameter value: a
     */
    LIST_PLACEHOLDER_WITH_QUOTATION,
    /**
     * This enumeration value indicate the parameter value is string which represents a list of numbers and included in
     * the wildcard, that is, the parameter value needs to be replaced later.
     * eg: ${a} -> parameter value: a
     */
    LIST_PLACEHOLDER,
    /**
     * This enumeration value indicate the parameter value is string and included in the wildcard, that is, the parameter
     * value needs to be replaced later.
     * eg: '${a}' -> parameter value: a
     */
    PLACEHOLDER_WITH_QUOTATION,
    /**
     * This enumeration value indicate the parameter value is number and included in the wildcard, that is, the parameter value
     * needs to be replaced later.
     * eg: ${a} -> parameter value: a
     */
    PLACEHOLDER,
    /**
     * This enumeration value indicate the parameter's type is 'String' and This string represents a list of strings,
     * with each element separated by ',' and wrapped in single quotes.
     * eg: "'a','b','c','d','e'"
     */
    LIST_WITH_QUOTATION,
    /**
     * This enumeration value indicate the parameter's type is 'String' and This string represents a list of numbers,
     * with each element separated by ','.
     * eg: "1,2,3,4,5"
     */
    LIST,
    /**
     * This enumeration value indicate the parameter's type is 'String'.
     */
    STRING,
    /**
     * This enumeration value indicate the parameter's type is 'int'.
     */
    INTEGER,
    /**
     * This enumeration value indicate the parameter's type is 'float'.
     */
    FLOAT,
    /**
     * This enumeration value indicate the parameter's type is 'boolean'.
     */
    BOOL,
    /**
     * This enumeration value indicate the parameter is NULL.
     */
    NULL
}
