package com.rofast.boot.modddels.data.interfaze;

import com.rofast.boot.common.anno.ModddelInterface;
import com.rofast.boot.modddels.data.ModddelApiAccessRule;

import java.util.List;

@ModddelInterface
public interface DataAccessRuleLoader {

    List<ModddelApiAccessRule> load();

}
