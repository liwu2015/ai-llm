package com.liwu.aillm.service;

import com.liwu.aillm.mcp.McpToolProvider;
import com.liwu.aillm.observability.AgentInvocation;
import com.liwu.aillm.observability.AgentObservability;
import com.liwu.aillm.tool.RagRetrieveTool;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.output.TokenUsage;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.Result;
import dev.langchain4j.service.UserMessage;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * 催收智能坐席 Agent 服务（LangChain4j 版）。
 *
 * <p>对话记忆按会话隔离：由 {@code chatMemoryProvider} 为每个 memoryId 创建独立的
 * 记忆窗口，避免单例 Agent 共享同一段记忆造成不同用户串话。</p>
 *
 * <p>可观测性：AiServices 返回 {@code Result<String>} 而非裸 String，
 * 一次调用同时拿到答案、token 用量、工具执行明细，记录到观测中心。</p>
 *
 * @author liwu
 */
@Service
public class CollectionAgentService {

    private static final int MAX_MESSAGES_PER_SESSION = 10;
    private static final int ANSWER_PREVIEW_LEN = 120;

    private final CollectionSupportAgent agent;
    private final AgentObservability observability;

    public CollectionAgentService(McpToolProvider mcpToolProvider,
                                  RagRetrieveTool ragRetrieveTool,
                                  ChatModel chatModel,
                                  AgentObservability observability) {
        this.observability = observability;
        String systemPrompt = """
                你是贷后催收智能坐席客服，严格遵守规则：
                1. 用户提供客户编号查欠款、逾期信息，调用query_debt_info；
                2. 用户询问外呼、短信催收记录调用query_collection_log；
                3. 用户咨询分期方案、还款方式，调用query_repay_plan；
                4. 用户咨询罚息减免、催收合规政策，**必须先调用searchKnowledge检索知识库**；
                5. 手机号、身份证必须脱敏，绝不明文展示；
                6. 所有业务政策以知识库检索结果为准，禁止编造规则；
                7. 多轮对话记住客户编号，后续提问无需重复输入；
                8. 回答简洁口语化，面向催收工作人员提供辅助查询。
                """;

        agent = AiServices.builder(CollectionSupportAgent.class)
                .chatModel(chatModel)
                .systemMessage(systemPrompt)
                .chatMemoryProvider(memoryId -> MessageWindowChatMemory.withMaxMessages(MAX_MESSAGES_PER_SESSION))
                .toolProvider(mcpToolProvider)
                .tools(ragRetrieveTool)
                .build();
    }

    public String chat(String userId, String sessionId, String userMsg) {
        String session = (sessionId == null || sessionId.isBlank())
                ? UUID.randomUUID().toString() : sessionId;
        String memoryId = userId + ":" + session;
        String traceId = UUID.randomUUID().toString().substring(0, 8);
        long start = System.nanoTime();

        try {
            Result<String> result = agent.chat(memoryId, userMsg);
            TokenUsage usage = result.tokenUsage();
            List<String> tools = result.toolExecutions().stream()
                    .map(t -> t.request().name()).toList();
            List<String> sources = RagRetrieveTool.consumeLastSources();

            observability.record(new AgentInvocation(
                    traceId, Instant.now(), "langchain4j", userId, session, userMsg,
                    preview(result.content()), elapsedMs(start),
                    n(usage == null ? null : usage.inputTokenCount()),
                    n(usage == null ? null : usage.outputTokenCount()),
                    n(usage == null ? null : usage.totalTokenCount()),
                    sources, tools, true, null
            ));
            return result.content();
        } catch (RuntimeException e) {
            RagRetrieveTool.consumeLastSources();
            observability.record(new AgentInvocation(
                    traceId, Instant.now(), "langchain4j", userId, session, userMsg,
                    "", elapsedMs(start), 0, 0, 0,
                    List.of(), List.of(), false, e.getClass().getSimpleName() + ": " + e.getMessage()
            ));
            throw e;
        }
    }

    private static String preview(String text) {
        if (text == null) return "";
        return text.length() <= ANSWER_PREVIEW_LEN ? text : text.substring(0, ANSWER_PREVIEW_LEN) + "...";
    }

    private static long elapsedMs(long startNano) {
        return (System.nanoTime() - startNano) / 1_000_000;
    }

    private static int n(Integer value) {
        return value == null ? 0 : value;
    }

    public interface CollectionSupportAgent {
        Result<String> chat(@MemoryId String sessionId, @UserMessage String userQuestion);
    }
}
