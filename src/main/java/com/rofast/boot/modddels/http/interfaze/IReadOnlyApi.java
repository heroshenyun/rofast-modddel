package com.rofast.boot.modddels.http.interfaze;

import com.rofast.boot.modddels.http.ModddelParam;

import java.lang.reflect.Method;
import java.util.List;

public interface IReadOnlyApi {
    String getPath();
    String getName();
    String getType();
    String getCheckType();
    String getAllowUsers();
    String getHttpMethod();
    Integer getLimitPerMinute();
    String getParamType();
    List<ModddelParam> getParamDesc();
    String getParamExample();
    String getParamCode();
    String getRespType();
    List<ModddelParam> getRespDesc();
    String getRespExample();
    String getRespCode();
    String getComment();

    Method getMethod();
}
