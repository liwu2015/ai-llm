package com.liwu.aillm.observability;

import java.time.Instant;
import java.util.List;

/**
 * 一次 Agent 调用的完整观测记录。
 *
 * <p>面试可讲：LLM 应用的可观测性比传统服务多三个维度——
 * token 成本、检索命中了什么、工具调用了什么。少了这些，线上出问题只能靠猜。</p>
 *
 * @author liwu
 */
public record AgentInvocation(
        String traceId,
        Instant timestamp,
        String framework,
        String userId,
        String sessionId,
        String question,
        String answerPreview,
        long latencyMs,
        int inputTokens,
        int outputTokens,
        int totalTokens,
        List<String> sources,
        List<String> tools,
        boolean success,
        String error
) {
}
