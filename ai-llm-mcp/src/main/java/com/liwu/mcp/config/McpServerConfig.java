package com.liwu.mcp.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.liwu.mcp.tool.CollectionTools;
import io.modelcontextprotocol.json.jackson2.JacksonMcpJsonMapper;
import io.modelcontextprotocol.server.McpServer;
import io.modelcontextprotocol.server.McpStatelessSyncServer;
import io.modelcontextprotocol.server.transport.HttpServletStatelessServerTransport;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.web.servlet.ServletRegistrationBean;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Duration;

/**
 * MCP 协议装配：Streamable HTTP 无状态传输 + 工具注册。
 *
 * <p>无状态模式不依赖会话 id，多副本部署免粘性。</p>
 *
 * @author liwu
 */
@Configuration
public class McpServerConfig {

    @Bean
    public HttpServletStatelessServerTransport mcpTransport(
            @Value("${mcp.endpoint:/mcp}") String endpoint,
            @Value("${mcp.max-request-size:4194304}") int maxRequestSize) {
        // Spring Boot 4 默认使用 Jackson 3，MCP SDK 依赖 Jackson 2，这里显式创建
        return HttpServletStatelessServerTransport.builder()
                .messageEndpoint(endpoint)
                .maxRequestSize(maxRequestSize)
                .jsonMapper(new JacksonMcpJsonMapper(new ObjectMapper()))
                .build();
    }

    @Bean(destroyMethod = "closeGracefully")
    public McpStatelessSyncServer mcpServer(
            HttpServletStatelessServerTransport transport,
            CollectionTools collectionTools,
            @Value("${mcp.server-name:ai-llm-mcp}") String serverName,
            @Value("${mcp.server-version:1.0.0}") String serverVersion) {
        return McpServer.sync(transport)
                .serverInfo(serverName, serverVersion)
                .requestTimeout(Duration.ofSeconds(15))
                .tools(collectionTools.specifications())
                .build();
    }

    @Bean
    public ServletRegistrationBean<HttpServletStatelessServerTransport> mcpServlet(
            HttpServletStatelessServerTransport transport,
            @Value("${mcp.endpoint:/mcp}") String endpoint) {
        ServletRegistrationBean<HttpServletStatelessServerTransport> registration =
                new ServletRegistrationBean<>(transport, endpoint, endpoint + "/*");
        registration.setName("mcpServlet");
        registration.setAsyncSupported(true);
        registration.setLoadOnStartup(1);
        return registration;
    }

}
