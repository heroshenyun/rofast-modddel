package com.rofast.boot;

import com.rofast.boot.modddels.data.IdSnowflakeGeneratorImpl;
import com.rofast.boot.modddels.data.interfaze.IdSnowflakeGenerator;

public class SnowIdTest {

    public static void main(String[] args) {
        IdSnowflakeGenerator snow = new IdSnowflakeGeneratorImpl() {
            @Override
            public long getWorkerId() {
                return 100;
            }
        };
        var id = snow.nextId();
        System.out.println(id);
        snow.parseId(id);


    }


}