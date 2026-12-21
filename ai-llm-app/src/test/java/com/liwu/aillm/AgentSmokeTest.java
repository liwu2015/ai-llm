package com.liwu.aillm;

import com.liwu.aillm.service.CollectionAgentService;
import com.liwu.aillm.springai.SpringAiAgentService;
import dev.langchain4j.data.embedding.Embedding;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingStore;
import io.modelcontextprotocol.client.McpSyncClient;
import io.modelcontextprotocol.spec.McpSchema;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

/**
 * Agent 冒烟测试：验证升级后两套 Agent bean 齐备、RAG 向量化与检索链路可用。
 *
 * @author liwu
 */
@SpringBootTest
class AgentSmokeTest {

    @MockitoBean
    private McpSyncClient mcpSyncClient;

    @Autowired
    private CollectionAgentService langchain4jAgent;

    @Autowired
    private SpringAiAgentService springAiAgent;

    @Autowired
    private EmbeddingModel embeddingModel;

    @Autowired
    private EmbeddingStore<TextSegment> embeddingStore;

    @Test
    void bothAgentsAreWired() {
        assertNotNull(langchain4jAgent, "LangChain4j Agent 应装配成功");
        assertNotNull(springAiAgent, "Spring AI Agent 应装配成功");
        when(mcpSyncClient.listTools())
                .thenReturn(new McpSchema.ListToolsResult(List.of(), null));
    }

    @Test
    void embeddingAndRetrievalWork() {
        // 1. 向量化确实能算出来（验证本地 embedding 模型在这台机器可用）
        Embedding vector = embeddingModel.embed("罚息减免规则").content();
        assertNotNull(vector);
        assertTrue(vector.vector().length > 0, "向量维度应大于 0");

        // 2. 检索链路可用（CommandLineRunner 已入库 3 条规则文档）
        var result = embeddingStore.search(EmbeddingSearchRequest.builder()
                .queryEmbedding(vector)
                .maxResults(3)
                .minScore(0.0)
                .build());
        assertNotNull(result);
        assertFalse(result.matches().isEmpty(), "应能检索到已入库的规则文档");
    }
}
