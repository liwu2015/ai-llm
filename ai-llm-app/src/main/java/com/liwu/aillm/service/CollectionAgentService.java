package com.liwu.aillm.service;

import com.liwu.aillm.mcp.McpToolProvider;
import com.liwu.aillm.tool.RagRetrieveTool;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.UserMessage;
import org.springframework.stereotype.Service;

import java.util.UUID;

/**
 * 催收智能坐席 Agent 服务。
 *
 * <p>对话记忆按会话隔离：由 {@code chatMemoryProvider} 为每个 memoryId 创建独立的
 * 记忆窗口，避免单例 Agent 共享同一段记忆造成不同用户串话。</p>
 *
 * @Author: liwu
 * @Description:
 * @Date: Create in 17:09 2026/7/10
 */
@Service
public class CollectionAgentService {

    /**
     * 单个会话保留的最大消息条数（用户消息 + 模型回复合计）
     */
    private static final int MAX_MESSAGES_PER_SESSION = 10;

    private final CollectionSupportAgent agent;

    public CollectionAgentService(McpToolProvider mcpToolProvider, RagRetrieveTool ragRetrieveTool, ChatModel chatModel) {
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
                // 每个 memoryId 一份独立记忆，替代原来全实例共享的单个 ChatMemory
                .chatMemoryProvider(memoryId -> MessageWindowChatMemory.withMaxMessages(MAX_MESSAGES_PER_SESSION))
                // 业务工具走 MCP 远程调用；知识检索仍留在应用内
                .toolProvider(mcpToolProvider)
                .tools(ragRetrieveTool)
                .build();
    }

    /**
     * 处理一轮对话。
     *
     * @param userId    当前登录用户，用于隔离记忆
     * @param sessionId 会话标识，同一用户多轮对话传同一值；为空时生成一次性会话
     * @param userMsg   用户问题
     * @return 模型回答
     */
    public String chat(String userId, String sessionId, String userMsg) {
        String session = (sessionId == null || sessionId.isBlank())
                ? UUID.randomUUID().toString()
                : sessionId;
        // memoryId 带上用户维度：即使拿到别人的 sessionId，也读不到对方的记忆
        return agent.chat(userId + ":" + session, userMsg);
    }

    public interface CollectionSupportAgent {

        /**
         * @param sessionId     会话标识，决定使用哪一份对话记忆
         * @param userQuestion  用户问题
         */
        String chat(@MemoryId String sessionId, @UserMessage String userQuestion);
    }
}
