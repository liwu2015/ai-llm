package com.liwu.aillm.springai;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * Spring AI 版催收智能坐席 Agent，与 LangChain4j 版 {@code CollectionAgentService} 同场景对照。
 *
 * <p>两者抽象差异（面试可直接讲）：</p>
 * <ul>
 *   <li>LangChain4j：{@code AiServices} 声明式接口 + {@code ToolProvider} + {@code chatMemoryProvider}，
 *       函数组合思想，工具清单由 Provider 动态提供（适合 MCP 动态工具）。</li>
 *   <li>Spring AI：{@code ChatClient} + Advisor 链，AOP 思想。记忆、RAG、日志都是可插拔 Advisor，
 *       顺序可控；工具通过注解静态注册，循环由 ToolCallingAdvisor 自动处理。</li>
 * </ul>
 *
 * <p>记忆隔离：ChatMemory 实例由每个 memoryId 独立持有（同 LangChain4j 版的用户维度隔离），
 * 通过 {@code ChatMemory.CONVERSATION_ID} 参数在调用时指定，避免多用户串话。</p>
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

    private final ChatClient chatClient;

    public SpringAiAgentService(ChatClient.Builder builder, SpringAiTools tools) {
        String systemPrompt = """
                你是贷后催收智能坐席客服，严格遵守规则：
                1. 用户查欠款、逾期信息，调用 queryDebtInfo；
                2. 用户咨询分期方案、罚息减免，调用 queryRepayPlan；
                3. 手机号、身份证必须脱敏，绝不明文展示；
                4. 所有业务政策以工具返回结果为准，禁止编造规则；
                5. 多轮对话记住客户编号，后续提问无需重复输入；
                6. 回答简洁口语化，面向催收工作人员提供辅助查询。
                """;

        // Advisor 链：记忆 Advisor 负责会话级上下文，工具调用由 ChatClient 内建循环处理。
        // 与 LangChain4j 的 AiServices.builder().tools(...).chatMemoryProvider(...) 一一对应。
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

    /**
     * 处理一轮对话，记忆按 userId + sessionId 隔离。
     *
     * @param userId    当前登录用户，用于隔离记忆
     * @param sessionId 会话标识，同一用户多轮对话传同一值；为空时生成一次性会话
     * @param userMsg   用户问题
     * @return 模型回答
     */
    public String chat(String userId, String sessionId, String userMsg) {
        String conversationId = (sessionId == null || sessionId.isBlank())
                ? UUID.randomUUID().toString()
                : userId + ":" + sessionId;
        logger.info("Spring AI Agent 会话, conversationId={}", conversationId);
        return chatClient.prompt()
                .user(userMsg)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, conversationId))
                .call()
                .content();
    }
}
