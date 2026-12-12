package com.rofast.boot.modddels.mcp.interfaze;

import com.rofast.boot.modddels.mcp.support.McpProtocol.*;
import reactor.core.publisher.Flux;

import java.util.List;
import java.util.Map;

/**
 * MCP 服务协议接口。
 * <p>
 * 应用端通过 @ValueObject/@DomainEntity 修饰实现类，纳入 Modddel 体系。
 * Controller 通过 env.env(modelCode) 获取实例，instanceof 检测后分发。
 * <p>
 * 无注解约束。实现了 McpProvider 的 Modddel 即为 MCP 服务。
 * Tools 为必选声明，Resources / Prompts 为可选能力，应用端按需实现。
 */
public interface McpProvider {

    /** MCP 服务名称 */
    String serverName();

    /** MCP 服务版本 */
    String serverVersion();

    /** 可选：给 LLM 的服务使用指引 */
    String instructions();

    // ====== Tools ======

    /** 声明本服务提供的 Tool 列表 */
    List<McpTool> defineTools();

    /** 声明哪些 Tool 走流式输出（返回 Flux） */
    default List<String> streamTools() { return List.of(); }

    /** 同步调用 Tool（非流式 Tool） */
    default McpCallToolResult callTool(String name, Map<String, Object> args) {
        throw new UnsupportedOperationException();
    }

    /** 流式调用 Tool（streamTools() 中声明的 Tool） */
    default Flux<?> callToolStream(String name, Map<String, Object> args) {
        throw new UnsupportedOperationException();
    }

    // ====== Resources ======

    /** 声明本服务暴露的资源列表（可选） */
    default List<McpResource> defineResources() { return List.of(); }

    /** 读取指定 URI 的资源内容 */
    default McpResourceResult readResource(String uri) {
        throw new UnsupportedOperationException();
    }

    // ====== Prompts ======

    /** 声明本服务提供的提示模板列表（可选） */
    default List<McpPrompt> definePrompts() { return List.of(); }

    /** 根据模板名和参数生成提示消息 */
    default List<McpMessage> getPrompt(String name, Map<String, Object> args) {
        throw new UnsupportedOperationException();
    }
}
