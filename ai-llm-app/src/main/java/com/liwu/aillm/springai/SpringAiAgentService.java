package com.liwu.aillm.springai;

import com.liwu.aillm.observability.AgentInvocation;
import com.liwu.aillm.observability.AgentObservability;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.metadata.Usage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Spring AI 版催收智能坐席 Agent，与 LangChain4j 版 {@code CollectionAgentService} 同场景对照。
 *
 * <p>两者抽象差异（面试可直接讲）：</p>
 * <ul>
 *   <li>LangChain4j：{@code AiServices} 声明式接口 + {@code ToolProvider} + {@code chatMemoryProvider}，
 *       函数组合思想，工具清单由 Provider 动态提供（适合 MCP 动态工具）；</li>
 *   <li>Spring AI：{@code ChatClient} + Advisor 链，AOP 思想。记忆、RAG、日志都是可插拔 Advisor，
 *       顺序可控；工具通过注解静态注册，循环由 ToolCallingAdvisor 自动处理。</li>
 * </ul>
 *
 * <p>记忆隔离：ChatMemory 实例由每个 memoryId 独立持有，通过
 * {@code ChatMemory.CONVERSATION_ID} 参数在调用时指定，避免多用户串话。</p>
 *
 * <p>版本说明：Spring AI 2.1 引入基于 {@code ChatMemoryRepository} 的新记忆体系，
 * 但尚未提供与 MessageWindowChatMemory 对等的开箱 Advisor 封装。{@code MessageChatMemoryAdvisor}
 * 虽标记 deprecated 但仍稳定可用，此处保留旧接口待新体系成熟后迁移——这是有意的版本判断，
 * 面试可作为"跟进框架演进但不盲目追新"的例子。</p>
 *
 * @author liwu
 */
@Service
@SuppressWarnings("deprecation")
public class SpringAiAgentService {

    private static final Logger logger = LoggerFactory.getLogger(SpringAiAgentService.class);
    private static final int MAX_MESSAGES_PER_SESSION = 10;
    private static final int ANSWER_PREVIEW_LEN = 120;

    private final ChatClient chatClient;
    private final AgentObservability observability;

    public SpringAiAgentService(ChatClient.Builder builder, SpringAiTools tools, AgentObservability observability) {
        this.observability = observability;
        String systemPrompt = """
                你是贷后催收智能坐席客服，严格遵守规则：
                1. 用户查欠款、逾期信息，调用 queryDebtInfo；
                2. 用户咨询分期方案、罚息减免，调用 queryRepayPlan；
                3. 手机号、身份证必须脱敏，绝不明文展示；
                4. 所有业务政策以工具返回结果为准，禁止编造规则；
                5. 多轮对话记住客户编号，后续提问无需重复输入；
                6. 回答简洁口语化，面向催收工作人员提供辅助查询。
                """;

        this.chatClient = builder
                .defaultSystem(systemPrompt)
                .defaultAdvisors(
                        MessageChatMemoryAdvisor.builder(
                                MessageWindowChatMemory.builder()
                                        .maxMessages(MAX_MESSAGES_PER_SESSION)
                                        .build())
                                .build())
                .defaultTools(tools)
                .build();
    }

    public String chat(String userId, String sessionId, String userMsg) {
        String conversationId = (sessionId == null || sessionId.isBlank())
                ? UUID.randomUUID().toString()
                : userId + ":" + sessionId;
        String traceId = UUID.randomUUID().toString().substring(0, 8);
        long start = System.nanoTime();
        logger.info("Spring AI Agent 会话, traceId={}, conversationId={}", traceId, conversationId);

        try {
            ChatResponse response = chatClient.prompt()
                    .user(userMsg)
                    .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                    .call()
                    .chatResponse();

            String content = response.getResult().getOutput().getText();
            Usage usage = response.getMetadata() == null ? null : response.getMetadata().getUsage();
            int input = usage == null || usage.getPromptTokens() == null ? 0 : usage.getPromptTokens();
            int output = usage == null || usage.getCompletionTokens() == null ? 0 : usage.getCompletionTokens();

            observability.record(new AgentInvocation(
                    traceId, Instant.now(), "spring-ai", userId, sessionId, userMsg,
                    preview(content), elapsedMs(start), input, output, input + output,
                    List.of(), List.of(), true, null
            ));
            return content;
        } catch (RuntimeException e) {
            observability.record(new AgentInvocation(
                    traceId, Instant.now(), "spring-ai", userId, sessionId, userMsg,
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
}
