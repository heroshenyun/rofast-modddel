package com.rofast.boot.modddels.http.support;

import com.rofast.boot.common.result.ModddelError;
import com.rofast.boot.modddels.http.ModddelParam;
import com.rofast.boot.modddels.http.interfaze.IReadOnlyApi;
import com.rofast.boot.tools.Tools;
import lombok.extern.log4j.Log4j2;

import java.util.*;

@SuppressWarnings({"rawtypes", "unchecked"})
@Log4j2
public class ApiMdBuilder {


    // ==================== Markdown生成 ====================

    public static String toMarkdown(List<? extends IReadOnlyApi> apis) {
        var sb = new StringBuilder();

        sb.append("# 接口文档\n\n");

        sb.append("## 统一返回结构 Result\n\n");
        sb.append("所有接口均返回统一的 `Result` 结构：\n\n");
        sb.append("| 字段 | 类型 | 说明 |\n");
        sb.append("|------|------|------|\n");
        sb.append("| code | int | 状态码，0=成功，其他见错误码表 |\n");
        sb.append("| message | String | 提示信息 |\n");
        sb.append("| data | T | 单条数据（与list互斥） |\n");
        sb.append("| list | List<T> | 列表数据（与data互斥） |\n");
        sb.append("| total | Long | 分页查询时的总记录数 |\n\n");

        sb.append("## 错误码 ModddelError\n\n");
        sb.append("| 错误码 | 说明 |\n");
        sb.append("|--------|------|\n");
        for (var err : ModddelError.values()) {
            sb.append("| ").append(err.code()).append(" | ").append(err.msg()).append(" |\n");
        }
        sb.append("\n");

        if (apis == null || apis.isEmpty()) {
            sb.append("暂无接口。\n");
            return sb.toString();
        }

        sb.append("---\n\n");
        sb.append("## 接口列表\n\n");

        for (int i = 0; i < apis.size(); i++) {
            var api = apis.get(i);
            sb.append("### ").append(i + 1).append(". ").append(api.getName()).append("\n\n");

            sb.append("- **路径**：`").append(api.getHttpMethod()).append(" ").append(api.getPath()).append("`\n");
            sb.append("- **权限**：").append(api.getCheckType()).append("\n");
            sb.append("- **允许角色**：").append(api.getAllowUsers()).append("\n");
            if (api.getLimitPerMinute() != null && api.getLimitPerMinute() > 0) {
                sb.append("- **限流**：").append(api.getLimitPerMinute()).append("次/分钟\n");
            }
            if (!Tools.isEmpty(api.getComment())) {
                sb.append("- **说明**：").append(api.getComment()).append("\n");
            }
            sb.append("\n");

            appendParamsTable(sb, "入参", api.getParamType(), api.getParamCode(), api.getParamDesc(), api.getParamExample());
            appendParamsTable(sb, "返回值", api.getRespType(), api.getRespCode(), api.getRespDesc(), api.getRespExample());
        }

        return sb.toString();
    }

    private static void appendParamsTable(StringBuilder sb, String title, String type, String code,
                                          List<ModddelParam> desc, String example) {
        sb.append("**").append(title).append("**");
        if (!Tools.isEmpty(type)) {
            sb.append("（类型：`").append(type).append("`");
            if (!Tools.isEmpty(code)) {
                sb.append("，模型：`").append(code).append("`");
            }
            sb.append("）");
        }
        sb.append("\n\n");

        if (desc != null && !desc.isEmpty()) {
            sb.append("| 字段 | 类型 | 名称 | 备注 |\n");
            sb.append("|------|------|------|------|\n");
            for (var p : desc) {
                sb.append("| ").append(nullToEmpty(p.getField()))
                        .append(" | ").append(nullToEmpty(p.getType()))
                        .append(" | ").append(nullToEmpty(p.getName()))
                        .append(" | ").append(nullToEmpty(p.getMemo()))
                        .append(" |\n");
            }
            sb.append("\n");
        }

        if (!Tools.isEmpty(example)) {
            sb.append("<details><summary>").append(title).append("示例</summary>\n\n");
            sb.append(example);
            sb.append("</details>\n\n");
        }
    }

    private static String nullToEmpty(String s) {
        return s == null ? "" : s;
    }
}
