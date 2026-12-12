package com.rofast.boot.modddels.http.interfaze;

import com.rofast.boot.common.anno.ModddelInterface;
import com.rofast.boot.modddels.http.LoginBlackList;

import java.util.List;

@ModddelInterface
public interface BlackListLoader {

    List<LoginBlackList> load();

    void syncExpireAt(LoginBlackList item);

}
