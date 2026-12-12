package com.rofast.boot.controller;

import com.rofast.boot.common.exceptions.BusinessException;
import com.rofast.boot.core.Modddel;
import com.rofast.boot.env.support.IModddelEnvironment;
import com.rofast.boot.modddels.http.ModddelAuth;
import com.rofast.boot.modddels.http.support.AuthOption;
import com.rofast.boot.modddels.mcp.interfaze.McpProvider;
import com.rofast.boot.modddels.mcp.support.McpProtocol.*;
import com.alibaba.fastjson.JSON;
import jakarta.servlet.http.HttpServletRequest;
import lombok.extern.log4j.Log4j2;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.http.codec.ServerSentEvent;
import org.springframework.web.bind.annotation.*;
import reactor.core.publisher.Flux;

import com.rofast.boot.tools.SpringUtils;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * MCP 协议统一入口。
 * <p>
 * 处理所有 /mcp/{modelCode} 的 JSON-RPC 2.0 请求，
 * 鉴权后分发到对应 McpProvider 实现。
 */
@Log4j2
@RestController
@RequestMapping("/mcp")
public class McpController {

    @Autowired
    private IModddelEnvironment env;
    @Autowired
    private HttpServletRequest request;

    @PostMapping(value = "/{modelCode}",
                 produces = {MediaType.APPLICATION_JSON_VALUE, MediaType.TEXT_EVENT_STREAM_VALUE})
    public Object handle(@PathVariable String modelCode,
                         @RequestBody JsonRpcRequest rpcReq) {
        Modddel<?> modddel = env.env(modelCode);
        if (!(modddel instanceof McpProvider provider)) {
            return error(rpcReq, -32601, "MCP 服务不存在: " + modelCode);
        }

        // 检查 MCP 鉴权配置
        String jwtUsers = SpringUtils.getProperty("modddels.jwt.user");
        if (jwtUsers == null || !List.of(jwtUsers.split(",")).contains("mcp")) {
            return error(rpcReq, -32600, "MCP 服务未配置鉴权：请在 modddels.jwt.user 中添加 mcp 类型");
        }

        // 鉴权（复用 ModddelAuth，自动注入 ThreadLocal）
        env.env(ModddelAuth.class).authHandler(
                AuthOption.LOGIN, new String[]{"mcp"}, request, null);
        
        // 流式 Tool 调用：直接返回 SSE
        if ("tools/call".equals(rpcReq.method())) {
            String toolName = (String) rpcReq.params().get("name");
            if (provider.streamTools().contains(toolName)) {
                return callToolStream(provider, rpcReq);
            }
        }

        // 同步分发
        Object result = switch (rpcReq.method()) {
            case "server/discover"      -> discover(provider);
            case "tools/list"           -> listWithCache("tools", provider.defineTools());
            case "tools/call"           -> callTool(provider, rpcReq);
            case "resources/list"       -> listWithCache("resources", provider.defineResources());
            case "resources/read"       -> readResource(provider, rpcReq);
            case "prompts/list"         -> listWithCache("prompts", provider.definePrompts());
            case "prompts/get"          -> getPrompt(provider, rpcReq);
            default -> throw new BusinessException("Unsupported MCP method: " + rpcReq.method());
        };

        return new JsonRpcResponse("2.0", rpcReq.id(), result, null);
    }

    /** server/discover：返回协议版本、能力、服务端信息 */
    private McpDiscoverResult discover(McpProvider provider) {
        Map<String, Object> capabilities = new LinkedHashMap<>();
        if (!provider.defineTools().isEmpty())     capabilities.put("tools", Map.of());
        if (!provider.defineResources().isEmpty()) capabilities.put("resources", Map.of());
        if (!provider.definePrompts().isEmpty())   capabilities.put("prompts", Map.of());

        Map<String, Object> meta = Map.of(
                "io.modelcontextprotocol/serverInfo", Map.of(
                        "name", provider.serverName(),
                        "version", provider.serverVersion()
                )
        );

        return new McpDiscoverResult(
                "complete",
                List.of("2026-07-28"),
                capabilities,
                meta,
                provider.instructions(),
                3_600_000L,
                "public"
        );
    }

    /** 列表响应：附带 resultType + 缓存元数据 */
    private Map<String, Object> listWithCache(String key, List<?> items) {
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("resultType", "complete");
        map.put(key, items);
        map.put("ttlMs", 300_000L);
        map.put("cacheScope", "private");
        return map;
    }

    private McpCallToolResult callTool(McpProvider provider, JsonRpcRequest rpcReq) {
        var params = rpcReq.params();
        String toolName = (String) params.get("name");
        @SuppressWarnings("unchecked")
        Map<String, Object> args = (Map<String, Object>) params.getOrDefault("arguments", Map.of());
        return provider.callTool(toolName, args);
    }

    /** 流式 Tool 调用：返回 SSE 流 */
    private Flux<ServerSentEvent<String>> callToolStream(McpProvider provider, JsonRpcRequest rpcReq) {
        var params = rpcReq.params();
        String toolName = (String) params.get("name");
        @SuppressWarnings("unchecked")
        Map<String, Object> args = (Map<String, Object>) params.getOrDefault("arguments", Map.of());

        var ctx = com.rofast.boot.tools.ThreadLocalTools.snapshot();
        Flux<?> eventFlux = provider.callToolStream(toolName, args);

        return eventFlux
                .doOnSubscribe(sub -> com.rofast.boot.tools.ThreadLocalTools.restore(ctx))
                .doFinally(signal -> com.rofast.boot.tools.ThreadLocalTools.clearSnapshot())
                .map(event -> {
                    var content = new McpContent("text", JSON.toJSONString(event));
                    var toolResult = new McpCallToolResult("complete", List.of(content), false);
                    var rpcResp = new JsonRpcResponse("2.0", rpcReq.id(), toolResult, null);
                    return ServerSentEvent.<String>builder()
                            .data(JSON.toJSONString(rpcResp))
                            .build();
                });
    }

    private McpResourceResult readResource(McpProvider provider, JsonRpcRequest rpcReq) {
        String uri = (String) rpcReq.params().get("uri");
        return provider.readResource(uri);
    }

    private Map<String, Object> getPrompt(McpProvider provider, JsonRpcRequest rpcReq) {
        var params = rpcReq.params();
        String name = (String) params.get("name");
        @SuppressWarnings("unchecked")
        Map<String, Object> args = (Map<String, Object>) params.getOrDefault("arguments", Map.of());
        Map<String, Object> map = new LinkedHashMap<>();
        map.put("resultType", "complete");
        map.put("messages", provider.getPrompt(name, args));
        return map;
    }

    private JsonRpcResponse error(JsonRpcRequest req, int code, String message) {
        return new JsonRpcResponse("2.0", req != null ? req.id() : null,
                null, new JsonRpcError(code, message));
    }
}
