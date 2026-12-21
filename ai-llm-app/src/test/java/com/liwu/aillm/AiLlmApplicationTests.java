package com.liwu.aillm;

import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.boot.test.context.SpringBootTest;

import java.util.List;

import static org.mockito.Mockito.when;

/**
 * 容器加载冒烟测试：验证两套 Agent（LangChain4j + Spring AI）的 bean 都能装配。
 *
 * <p>MCP 工具服务是外部依赖，单测环境没有 8081 服务，这里 mock 掉客户端，
 * 让测试聚焦在"应用自身 bean 是否冲突/缺失"这一件事上。</p>
 *
 * @author liwu
 */
@SpringBootTest
class AiLlmApplicationTests {

    @MockitoBean
    private McpSyncClient mcpSyncClient;

    @Test
    void contextLoads() {
        when(mcpSyncClient.listTools())
                .thenReturn(new McpSchema.ListToolsResult(List.of(), null));
    }
}
