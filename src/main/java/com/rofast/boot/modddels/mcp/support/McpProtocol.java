package com.rofast.boot.modddels.mcp.support;

import com.alibaba.fastjson.JSON;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MCP 协议 DTO 集合。
 * 对应 MCP 2026-07-28 规范的 JSON-RPC 2.0 消息格式。
 */
public final class McpProtocol {

    private McpProtocol() {}

    // ==================== JSON-RPC 信封 ====================

    public record JsonRpcRequest(
            String jsonrpc,
            Object id,
            String method,
            Map<String, Object> params
    ) {}

    public record JsonRpcResponse(
            String jsonrpc,
            Object id,
            Object result,
            JsonRpcError error
    ) {}

    public record JsonRpcError(int code, String message) {}

    // ==================== Tool ====================

    public record McpTool(
            String name,
            String description,
            Map<String, Object> inputSchema
    ) {
        /**
         * 便捷构建：简单 string 属性。
         *
         * @param name        Tool 名称
         * @param description Tool 描述
         * @param props       属性名 → 类型（如 "query" → "string"）
         * @param required    必填属性名列表
         */
        public static McpTool of(String name, String description,
                                  Map<String, String> props, List<String> required) {
            Map<String, Object> properties = new LinkedHashMap<>();
            props.forEach((k, v) -> properties.put(k, Map.of("type", v)));
            return new McpTool(name, description, Map.of(
                    "type", "object",
                    "properties", properties,
                    "required", required
            ));
        }
    }

    public record McpCallToolResult(
            String resultType,
            List<McpContent> content,
            boolean isError
    ) {
        public static McpCallToolResult success(String text) {
            return new McpCallToolResult("complete", List.of(new McpContent("text", text)), false);
        }

        public static McpCallToolResult successWithObj(Object data) {
            return success(JSON.toJSONString(data));
        }

        public static McpCallToolResult error(String message) {
            return new McpCallToolResult("complete", List.of(new McpContent("text", message)), true);
        }
    }

    public record McpContent(String type, String text) {}

    // ==================== Resource ====================

    public record McpResource(
            String uri,
            String name,
            String description,
            String mimeType
    ) {}

    public record McpResourceResult(
            String resultType,
            List<McpResourceContent> contents
    ) {
        public static McpResourceResult text(String uri, String text, String mimeType) {
            return new McpResourceResult("complete", List.of(
                    new McpResourceContent(uri, mimeType, text)));
        }
    }

    public record McpResourceContent(String uri, String mimeType, String text) {}

    // ==================== Resource Template ====================

    public record McpResourceTemplate(
            String uriTemplate,
            String name,
            String description,
            String mimeType
    ) {}

    // ==================== Prompt ====================

    public record McpPrompt(
            String name,
            String description,
            List<McpPromptArgument> arguments
    ) {}

    public record McpPromptArgument(
            String name,
            String description,
            boolean required
    ) {}

    public record McpMessage(String role, String content) {}

    // ==================== Discovery ====================

    public record McpDiscoverResult(
            String resultType,
            List<String> supportedVersions,
            Map<String, Object> capabilities,
            Map<String, Object> _meta,
            String instructions,
            long ttlMs,
            String cacheScope
    ) {}
}
