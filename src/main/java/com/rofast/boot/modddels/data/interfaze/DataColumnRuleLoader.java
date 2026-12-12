package com.rofast.boot.modddels.data.interfaze;

import com.rofast.boot.common.anno.ModddelInterface;
import com.rofast.boot.modddels.data.ModddelDataColumnRule;

import java.util.List;

@ModddelInterface
public interface DataColumnRuleLoader {

    List<ModddelDataColumnRule> load();

}
