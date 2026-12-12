package com.rofast.boot.modddels.config.interfaze;

import com.rofast.boot.common.anno.ModddelInterface;

import java.util.List;

@ModddelInterface
public interface ModddelDict {

    void load(List<String> dictCodes);


}