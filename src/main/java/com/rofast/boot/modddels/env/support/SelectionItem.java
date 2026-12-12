package com.rofast.boot.modddels.env.support;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class SelectionItem {

    private Object value;

    private String name;

    @Override
    public String toString(){
        return "{'" + value + "':'" + name + "'}";
    }

    public static void main(String[] args) {
        System.out.println(new SelectionItem(ModddelType.VALUE_OBJECT, "值对象"));
    }

}
