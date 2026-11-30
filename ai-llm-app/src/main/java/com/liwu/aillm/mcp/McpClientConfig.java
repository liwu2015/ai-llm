package com.liwu.aillm.mcp;

import io.modelcontextprotocol.client.McpClient;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.client.transport.HttpClientStreamableHttpTransport;
import io.modelcontextprotocol.spec.McpSchema;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * MCP 客户端配置：连接 ai-llm-mcp 的 Streamable HTTP 端点。
 *
 * <p>工具不在本进程内，全部通过 MCP 协议远程调用；启动时完成握手，
 * 服务不可用直接启动失败，避免模型在“没有工具”的状态下瞎答。</p>
 *
 * @author liwu
 */
@Configuration
public class McpClientConfig {

    private static final Logger logger = LoggerFactory.getLogger(McpClientConfig.class);

    @Bean(destroyMethod = "closeGracefully")
    public McpSyncClient mcpSyncClient(@Value("${app.mcp.url}") String baseUrl,
                                       @Value("${app.mcp.endpoint:/mcp}") String endpoint) {
        HttpClientStreamableHttpTransport transport = HttpClientStreamableHttpTransport.builder(baseUrl)
                .endpoint(endpoint)
                .build();
        McpSyncClient client = McpClient.sync(transport)
                .clientInfo(new McpSchema.Implementation("ai-llm", "1.0.0"))
                .requestTimeout(Duration.ofSeconds(30))
                .build();
        try {
            client.initialize();
            logger.info("MCP 工具服务连接成功, url={}{}, tools={}",
                    baseUrl, endpoint, client.listTools().tools().size());
        } catch (Exception e) {
            throw new IllegalStateException(
                    "MCP 工具服务连接失败，请先启动 ai-llm-mcp（" + baseUrl + endpoint + "）", e);
        }
        return client;
    }

}
