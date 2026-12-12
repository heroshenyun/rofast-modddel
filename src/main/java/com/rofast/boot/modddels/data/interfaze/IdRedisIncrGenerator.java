package com.rofast.boot.modddels.data.interfaze;


import com.rofast.boot.common.anno.ModddelInterface;
import com.rofast.boot.core.Modddel;

@ModddelInterface
public interface IdRedisIncrGenerator extends IdGenerator {

    String nextId(Class<? extends Modddel> clazz);

}
