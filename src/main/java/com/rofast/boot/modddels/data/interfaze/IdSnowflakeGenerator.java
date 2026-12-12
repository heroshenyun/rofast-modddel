package com.rofast.boot.modddels.data.interfaze;

import com.rofast.boot.common.anno.ModddelInterface;

@ModddelInterface
public interface IdSnowflakeGenerator  extends IdGenerator{

    long getWorkerId();

    boolean testAndKeep();

    String nextId();

    void parseId(String id);
}
