package com.rofast.boot.common.result;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class ModddelErrorDTO {

    private int code;
    private String msg;

    public static ModddelErrorDTO from(IModddelError error) {
        return new ModddelErrorDTO(error.code(), error.msg());
    }
}
