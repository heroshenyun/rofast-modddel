package com.rofast.boot.modddels.http.interfaze;

import com.rofast.boot.common.anno.ModddelInterface;
import com.rofast.boot.common.result.ModddelErrorDTO;
import com.rofast.boot.modddels.http.ModddelApi;

import java.util.List;

@ModddelInterface
public interface ServiceApi {

    List<ModddelApi> serviceApi() ;

    List<ModddelErrorDTO> serviceErrors();

}
