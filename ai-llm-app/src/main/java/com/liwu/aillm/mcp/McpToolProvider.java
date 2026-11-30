package com.liwu.aillm.mcp;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.ObjectMapper;
import dev.langchain4j.agent.tool.ToolExecutionRequest;
import dev.langchain4j.agent.tool.ToolSpecification;
import dev.langchain4j.model.chat.request.json.JsonObjectSchema;
import dev.langchain4j.service.tool.ToolExecutor;
import dev.langchain4j.service.tool.ToolProvider;
import dev.langchain4j.service.tool.ToolProviderRequest;
import dev.langchain4j.service.tool.ToolProviderResult;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 把 MCP 远端工具桥接成 LangChain4j 的 {@link ToolProvider}。
 *
 * <p>工具清单在首次调用时从 MCP 服务拉取并缓存；执行时按名字转发 {@code tools/call}，
 * 入参 JSON 直接透传，不做二次映射。</p>
 *
 * @author liwu
 */
@Component
public class McpToolProvider implements ToolProvider {

    private static final Logger logger = LoggerFactory.getLogger(McpToolProvider.class);

    private static final String TYPE = "type";
    private static final String PROPERTIES = "properties";
    private static final String REQUIRED = "required";
    private static final String DESCRIPTION = "description";

    private final McpSyncClient mcpClient;

    /**
     * Spring Boot 4 默认使用 Jackson 3，不自动提供 Jackson 2 的 ObjectMapper，故自行创建
     */
    private final ObjectMapper objectMapper = new ObjectMapper();

    /**
     * 工具清单缓存：MCP 服务端工具在运行期不变时只拉一次
     */
    private volatile ToolProviderResult cachedTools;

    public McpToolProvider(McpSyncClient mcpClient) {
        this.mcpClient = mcpClient;
    }

    @Override
    public ToolProviderResult provideTools(ToolProviderRequest request) {
        ToolProviderResult result = cachedTools;
        if (result != null) {
            return result;
        }
        synchronized (this) {
            if (cachedTools == null) {
                cachedTools = loadTools();
            }
            return cachedTools;
        }
    }

    /**
     * 从 MCP 服务拉取工具并转换成 LangChain4j 规格 + 执行器。
     */
    private ToolProviderResult loadTools() {
        Map<ToolSpecification, ToolExecutor> tools = new LinkedHashMap<>();
        List<McpSchema.Tool> remoteTools = mcpClient.listTools().tools();
        for (McpSchema.Tool remoteTool : remoteTools) {
            tools.put(toSpecification(remoteTool),
                    (ToolExecutionRequest request, Object memoryId) -> execute(request));
            logger.info("加载 MCP 工具: {}", remoteTool.name());
        }
        logger.info("MCP 工具加载完成, 共 {} 个", tools.size());
        return new ToolProviderResult(tools);
    }

    /**
     * 转发一次工具调用，返回文本给模型。
     */
    private String execute(ToolExecutionRequest request) {
        Map<String, Object> arguments = parseArguments(request.arguments());
        McpSchema.CallToolResult result = mcpClient.callTool(
                new McpSchema.CallToolRequest(request.name(), arguments));
        String text = extractText(result);
        if (Boolean.TRUE.equals(result.isError())) {
            // 不抛异常：把失败原因交回模型，让它向用户解释或换一种问法
            logger.warn("MCP 工具返回错误, tool={}, message={}", request.name(), text);
            return "工具执行失败：" + text;
        }
        return text;
    }

    /**
     * MCP Tool 的 inputSchema 转 LangChain4j 的 JsonObjectSchema。
     */
    private ToolSpecification toSpecification(McpSchema.Tool remoteTool) {
        JsonObjectSchema.Builder schemaBuilder = JsonObjectSchema.builder();
        Map<String, Object> inputSchema = remoteTool.inputSchema();
        if (inputSchema != null) {
            Object properties = inputSchema.get(PROPERTIES);
            if (properties instanceof Map<?, ?> propertyMap) {
                propertyMap.forEach((name, definition) -> addProperty(schemaBuilder,
                        String.valueOf(name), definition));
            }
            if (inputSchema.get(REQUIRED) instanceof List<?> requiredNames) {
                schemaBuilder.required(requiredNames.stream().map(String::valueOf).toList());
            }
        }
        return ToolSpecification.builder()
                .name(remoteTool.name())
                .description(Objects.toString(remoteTool.description(), ""))
                .parameters(schemaBuilder.build())
                .build();
    }

    /**
     * 只处理演示所需的基础类型，其余一律当字符串处理。
     */
    private void addProperty(JsonObjectSchema.Builder schemaBuilder, String name, Object definition) {
        if (!(definition instanceof Map<?, ?> definitionMap)) {
            schemaBuilder.addStringProperty(name, "");
            return;
        }
        String type = Objects.toString(definitionMap.get(TYPE), "string");
        String description = Objects.toString(definitionMap.get(DESCRIPTION), "");
        switch (type) {
            case "integer" -> schemaBuilder.addIntegerProperty(name, description);
            case "number" -> schemaBuilder.addNumberProperty(name, description);
            case "boolean" -> schemaBuilder.addBooleanProperty(name, description);
            default -> schemaBuilder.addStringProperty(name, description);
        }
    }

    /**
     * 工具入参 JSON 转 Map，空串视为无参。
     */
    private Map<String, Object> parseArguments(String argumentsJson) {
        if (argumentsJson == null || argumentsJson.isBlank()) {
            return Map.of();
        }
        try {
            return objectMapper.readValue(argumentsJson, new TypeReference<Map<String, Object>>() {
            });
        } catch (Exception e) {
            throw new IllegalArgumentException("MCP 工具入参不是合法 JSON: " + argumentsJson, e);
        }
    }

    /**
     * 拼接 MCP 返回的文本内容。
     */
    private static String extractText(McpSchema.CallToolResult result) {
        if (result.content() == null) {
            return "";
        }
        StringBuilder text = new StringBuilder();
        for (McpSchema.Content content : result.content()) {
            if (content instanceof McpSchema.TextContent textContent) {
                text.append(textContent.text());
            }
        }
        return text.toString();
    }

}
