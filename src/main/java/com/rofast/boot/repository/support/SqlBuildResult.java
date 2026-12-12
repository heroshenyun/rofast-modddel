package com.rofast.boot.repository.support;

import java.util.ArrayList;
import java.util.List;

public class SqlBuildResult {
    private final StringBuilder sql = new StringBuilder();
    private final List<Object> params = new ArrayList<>();

    public void appendSql(String fragment) {
        sql.append(fragment);
    }

    public void addParam(Object value) {
        params.add(value);
    }

    public void addParams(List<?> values) {
        params.addAll(values);
    }

    public String getSql() {
        return sql.toString();
    }

    public Object[] getParamsArray() {
        return params.toArray();
    }

    public List<Object> getParams() {
        return params;
    }

    public boolean isEmpty() {
        return sql.isEmpty();
    }

    public void merge(SqlBuildResult other) {
        sql.append(other.sql);
        params.addAll(other.params);
    }
}