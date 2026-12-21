package com.liwu.aillm;

import com.liwu.aillm.observability.AgentInvocation;
import com.liwu.aillm.observability.AgentObservability;
import com.liwu.aillm.structured.AgentAnswer;
import com.liwu.aillm.structured.AgentAnswerParser;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * 工程化能力单测：结构化输出校验 + 可观测性统计。
 * 纯本地，不依赖 API key 和 Spring 容器。
 *
 * @author liwu
 */
class EngineeringFeatureTest {

    private final AgentAnswerParser parser = new AgentAnswerParser();

    @Test
    void parserAcceptsValidJson() {
        String raw = """
                {"answer":"逾期8~15天一次性结清可减免5%罚息",
                 "sources":["罚息减免规则"],"riskLevel":"LOW",
                 "confidence":0.92,"needHumanReview":false}
                """;
        AgentAnswer a = parser.parse(raw);
        assertEquals("LOW", a.riskLevel().name());
        assertEquals(0.92, a.confidence(), 1e-9);
        assertTrue(a.sources().contains("罚息减免规则"));
        assertFalse(a.needHumanReview());
    }

    @Test
    void parserStripsMarkdownFence() {
        String raw = "```json\n{\"answer\":\"禁止威胁客户\",\"sources\":[\"催收合规话术规范\"],"
                + "\"riskLevel\":\"HIGH\",\"confidence\":0.99,\"needHumanReview\":true}\n```";
        AgentAnswer a = parser.parse(raw);
        assertEquals("HIGH", a.riskLevel().name());
    }

    @Test
    void parserRejectsBadConfidence() {
        String raw = "{\"answer\":\"x\",\"sources\":[],\"riskLevel\":\"LOW\",\"confidence\":95,\"needHumanReview\":false}";
        assertThrows(AgentAnswerParser.ParseException.class, () -> parser.parse(raw));
    }

    @Test
    void parserRejectsHighRiskWithoutReview() {
        String raw = "{\"answer\":\"x\",\"sources\":[],\"riskLevel\":\"HIGH\",\"confidence\":0.9,\"needHumanReview\":false}";
        assertThrows(AgentAnswerParser.ParseException.class, () -> parser.parse(raw));
    }

    @Test
    void observabilityAggregatesCorrectly() {
        AgentObservability obs = new AgentObservability();
        obs.record(inv("t1", "langchain4j", 100, 50, 120, true, List.of("searchKnowledge"), List.of("罚息减免规则")));
        obs.record(inv("t2", "spring-ai", 80, 20, 80, true, List.of(), List.of()));
        obs.record(inv("t3", "langchain4j", 0, 0, 30, false, List.of(), List.of()));

        var summary = obs.summary();
        assertEquals(3L, summary.get("totalCalls"));
        assertEquals(1L, summary.get("failedCalls"));
        assertEquals(180L, summary.get("inputTokens"));
        assertEquals(70L, summary.get("outputTokens"));
        assertEquals(2L, ((java.util.Map<?, ?>) summary.get("callsByFramework")).get("langchain4j"));
        assertEquals(1L, ((java.util.Map<?, ?>) summary.get("toolCalls")).get("searchKnowledge"));
        assertEquals(2, obs.recent(2).size());
    }

    private static AgentInvocation inv(String id, String framework, int in, int out,
                                       long latency, boolean ok, List<String> tools, List<String> sources) {
        return new AgentInvocation(id, Instant.now(), framework, "u1", "s1", "q",
                "a", latency, in, out, in + out, sources, tools, ok, ok ? null : "boom");
    }
}
