package com.liwu.aillm.eval;

import com.liwu.aillm.service.CollectionAgentService;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.service.AiServices;
import dev.langchain4j.service.MemoryId;
import dev.langchain4j.service.UserMessage;
import dev.langchain4j.memory.chat.MessageWindowChatMemory;
import dev.langchain4j.agent.tool.Tool;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * 端到端答案评测（需真实 API key）：调 Agent 生成答案，用要点覆盖率打分。
 *
 * <p>两种模式：
 * <ol>
 *   <li>完整模式：注入 {@link CollectionAgentService}，真的走 MCP 工具 + RAG 链路，
 *       答案要点覆盖率 = 命中 keyPoints 数 / 总 keyPoints 数；</li>
 *   <li>LLM-as-judge 模式：让模型按 0-2 分给每条答案打分（可选，extra 一次模型调用）。</li>
 * </ol>
 *
 * <p>本机无 key 时由测试类跳过，脚本保留——配好 DEEPSEEK_API_KEY + 启动 MCP 后一键跑。</p>
 *
 * @author liwu
 */
public final class AnswerEvaluator {

    private AnswerEvaluator() {
    }

    public record Result(
            int total,
            int totalPoints,
            int hitPoints,
            double coverage,
            List<String> details
    ) {
    }

    /** 要点覆盖率评分：答案包含多少标注要点 */
    public static Result evaluate(List<GoldenCase> cases, CollectionAgentService agent) {
        List<GoldenCase> ragCases = cases.stream()
                .filter(c -> "RAG".equals(c.category()))
                .filter(c -> c.keyPoints() != null && !c.keyPoints().isEmpty())
                .toList();

        int totalPoints = 0;
        int hitPoints = 0;
        List<String> details = new ArrayList<>();

        for (GoldenCase c : ragCases) {
            String answer;
            try {
                answer = agent.chat("eval-" + UUID.randomUUID(), c.id(), c.question());
            } catch (Exception e) {
                details.add(String.format("| %s | %s | 调用失败: %s |%n", c.id(), c.question(), e.getMessage()));
                totalPoints += c.keyPoints().size();
                continue;
            }
            int hit = 0;
            for (String point : c.keyPoints()) {
                totalPoints++;
                if (answer.contains(point)) {
                    hitPoints++;
                    hit++;
                }
            }
            details.add(String.format("| %s | %s | %d/%d | %s |%n",
                    c.id(), c.question(), hit, c.keyPoints().size(), answer.replace("\n", " ").substring(0, Math.min(80, answer.length()))));
        }

        return new Result(ragCases.size(), totalPoints, hitPoints,
                totalPoints == 0 ? 0 : (double) hitPoints / totalPoints,
                List.copyOf(details));
    }

    /**
     * 用 judge agent 跑评测：不依赖 MCP 服务，只挂本地检索工具。
     * 与 {@link #evaluate(List, CollectionAgentService)} 打分逻辑相同，区别只在 Agent 来源。
     */
    public static Result evaluateWithAgent(List<GoldenCase> cases, JudgeAgent agent) {
        List<GoldenCase> ragCases = cases.stream()
                .filter(c -> "RAG".equals(c.category()))
                .filter(c -> c.keyPoints() != null && !c.keyPoints().isEmpty())
                .toList();

        int totalPoints = 0;
        int hitPoints = 0;
        List<String> details = new ArrayList<>();

        for (GoldenCase c : ragCases) {
            String answer;
            try {
                answer = agent.chat("e2e-" + UUID.randomUUID(), c.question());
            } catch (Exception e) {
                details.add(String.format("| %s | %s | 调用失败: %s |%n", c.id(), c.question(), e.getMessage()));
                totalPoints += c.keyPoints().size();
                continue;
            }
            int hit = 0;
            for (String point : c.keyPoints()) {
                totalPoints++;
                if (answer.contains(point)) {
                    hitPoints++;
                    hit++;
                }
            }
            String safe = answer.replace("\n", " ").substring(0, Math.min(80, answer.length()));
            details.add(String.format("| %s | %s | %d/%d | %s |%n",
                    c.id(), c.question(), hit, c.keyPoints().size(), safe));
        }
        return new Result(ragCases.size(), totalPoints, hitPoints,
                totalPoints == 0 ? 0 : (double) hitPoints / totalPoints,
                List.copyOf(details));
    }

    /**
     * 纯模型版 judge：不依赖 MCP，用一个只挂检索工具的轻量 Agent 跑答案。
     * 供无 MCP 环境、但有 key 时做端到端冒烟。
     */
    public interface JudgeAgent {
        String chat(@MemoryId String memoryId, @UserMessage String question);
    }

    /** 探针工具：让 judge agent 也能回答政策问题（ delegate 到外部传入的检索函数） */
    public static JudgeAgent buildJudgeAgent(ChatModel model, RetrievalFn retrievalFn) {
        class Probe {
            @Tool(description = "检索催收政策知识库，回答罚息减免、合规、分期规则时必须调用")
            public String searchKnowledge(String question) {
                return retrievalFn.retrieve(question);
            }
        }
        return AiServices.builder(JudgeAgent.class)
                .chatModel(model)
                .systemMessage("你是催收业务客服，政策问题必须调用 searchKnowledge 检索知识库，禁止编造规则。回答简洁。")
                .chatMemoryProvider(id -> MessageWindowChatMemory.withMaxMessages(10))
                .tools(new Probe())
                .build();
    }

    @FunctionalInterface
    public interface RetrievalFn {
        String retrieve(String question);
    }
}
