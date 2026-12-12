package com.rofast.boot.modddels.data.interfaze;

import com.rofast.boot.common.anno.ModddelInterface;
import com.rofast.boot.modddels.data.ModddelDataLineRule;

import java.util.List;

@ModddelInterface
public interface DataLineRuleLoader {

    List<ModddelDataLineRule> load();

}
