package com.rofast.boot.env.support;

import java.util.List;

public interface InitData<T> {

    List<T> justInsert();

    List<T> insertOrUpdate();

}
