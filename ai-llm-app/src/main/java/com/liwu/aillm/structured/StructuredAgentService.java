package com.liwu.aillm.structured;

import com.liwu.aillm.observability.AgentInvocation;
import com.liwu.aillm.observability.AgentObservability;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.request.ChatRequest;
import dev.langchain4j.model.chat.response.ChatResponse;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * 结构化输出 Agent：JSON schema 约束 + 校验失败自动重试 + 最终兜底。
 *
 * <p>流程：模型返回原始文本 -> 解析器校验 -> 失败则把错误回喂给模型重试（最多 N 次）
 * -> 仍失败则返回带 needHumanReview=true 的兜底对象，绝不把坏 JSON 泄漏给下游。</p>
 *
 * <p>面试可讲：结构化输出的三个层次——① prompt 约束 schema ② 解析器做类型/业务校验
 * ③ 失败重试与降级。只做①不做②③，线上一定会被模型不守规矩的输出打穿。</p>
 *
 * @author liwu
 */
@Service
public class StructuredAgentService {

    private static final int MAX_RETRIES = 2;
    private static final String SYSTEM_RULE = """
            你是贷后催收智能坐席。回答必须基于工具/知识库返回的事实，禁止编造政策。
            """ + AgentAnswerParser.schemaDescription();

    private final ChatModel chatModel;
    private final AgentAnswerParser parser = new AgentAnswerParser();
    private final AgentObservability observability;

    public StructuredAgentService(ChatModel chatModel, AgentObservability observability) {
        this.chatModel = chatModel;
        this.observability = observability;
    }

    public AgentAnswer chat(String userId, String question) {
        String traceId = UUID.randomUUID().toString().substring(0, 8);
        long start = System.nanoTime();
        StringBuilder attempts = new StringBuilder();
        int inputTokens = 0, outputTokens = 0;

        try {
            String currentPrompt = question;
            AgentAnswer parsed = null;
            for (int attempt = 1; attempt <= MAX_RETRIES; attempt++) {
                ChatRequest request = ChatRequest.builder()
                        .messages(List.of(
                                dev.langchain4j.data.message.SystemMessage.from(SYSTEM_RULE),
                                UserMessage.from(currentPrompt)))
                        .build();
                ChatResponse response = chatModel.chat(request);
                if (response.metadata() != null && response.metadata().tokenUsage() != null) {
                    inputTokens += n(response.metadata().tokenUsage().inputTokenCount());
                    outputTokens += n(response.metadata().tokenUsage().outputTokenCount());
                }
                String raw = response.aiMessage().text();
                attempts.append("attempt").append(attempt).append(": ").append(raw).append("\n");
                try {
                    parsed = parser.parse(raw);
                    break;
                } catch (AgentAnswerParser.ParseException e) {
                    // 把校验错误回喂给模型，让它按 schema 重新生成
                    currentPrompt = "上次输出校验失败：" + e.getMessage()
                            + "\n请严格按 schema 重新输出，仅返回 JSON：\n" + question;
                }
            }

            AgentAnswer answer = parsed == null
                    ? AgentAnswerParser.fallback("模型输出多次校验失败，已转人工复核")
                    : parsed;
            observability.record(new AgentInvocation(
                    traceId, Instant.now(), "structured", userId, "n/a", question,
                    answer.answer(), (System.nanoTime() - start) / 1_000_000,
                    inputTokens, outputTokens, inputTokens + outputTokens,
                    answer.sources(), List.of(), parsed != null,
                    parsed == null ? "schema validation failed after " + MAX_RETRIES + " retries" : null
            ));
            return answer;
        } catch (RuntimeException e) {
            observability.record(new AgentInvocation(
                    traceId, Instant.now(), "structured", userId, "n/a", question,
                    "", (System.nanoTime() - start) / 1_000_000, 0, 0, 0,
                    List.of(), List.of(), false, e.getClass().getSimpleName() + ": " + e.getMessage()
            ));
            throw e;
        }
    }

    private static int n(Integer v) {
        return v == null ? 0 : v;
    }
}
