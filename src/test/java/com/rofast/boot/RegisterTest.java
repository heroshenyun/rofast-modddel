package com.rofast.boot;

import com.rofast.boot.zoneForTest.dontscan.School;
import com.rofast.boot.env.support.IModddelEnvironment;
import com.rofast.boot.env.ModddelEnvironment;
import com.rofast.boot.env.ModddelBootstrap;

public class RegisterTest {


    public static void main(String[] args) {
        IModddelEnvironment env = new ModddelEnvironment();

        ModddelBootstrap.build()
                .scan("com.rofast.boot")
                .register(School.class)
//                .doNotScan("com.rofast.boot.dontscan")
//                .exclude(School.class)
                .exclude("school")
                .start(env);

    }

}
