package com.rofast.boot.modddels.env.support;

import com.rofast.boot.modddels.env.interfaze.Selection;

import java.util.List;

public enum IdSource implements Selection {

        /** 雪花算法（Snowflake / Leaf-snowflake） */
        SNOWFLAKE,

        /** 号段模式（Leaf-segment / TinyID） */
        DB_SEGMENT,

        REDIS_INCR,

        /** 外部传入 ID（幂等 / 迁移 / 人工指定） */
        EXTERNAL;

        @Override
        public List<SelectionItem> getSelections() {
                return List.of(
                        new SelectionItem("SNOWFLAKE", "雪花算法"),
                        new SelectionItem("DB_SEGMENT", "DB号段模式"),
                        new SelectionItem("REDIS_INCR", "Redis自增"),
                        new SelectionItem("EXTERNAL", "外部传入")
                );
        }
}
