package com.rofast.boot;

import com.alibaba.fastjson.JSONObject;
import com.rofast.boot.common.result.Result;
import com.rofast.boot.modddels.data.IdDbSegmentGeneratorImpl;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Map;

public class MyTest {

    @Test
    public void test1() {
        var map = Map.of("time", LocalDateTime.now());
        System.out.println(JSONObject.toJSONString(map));
        var idDb = new IdDbSegmentGeneratorImpl();
        idDb.setCrtAt(LocalDateTime.now());
        System.out.println(JSONObject.toJSONString(idDb));
    }

    public Result<Map<String,Object>> test(){
        return Result.okWithObj(null);
    }

}