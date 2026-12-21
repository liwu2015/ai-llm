package com.liwu.aillm.structured;

import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.json.JsonMapper;

import java.util.List;

/**
 * 结构化输出解析器：JSON -> DTO + 业务校验。
 *
 * <p>模型返回的 JSON 不总可靠：可能带 ```json 代码块围栏、可能字段缺失、
 * 可能 confidence 写成 95 而不是 0.95。解析器负责清洗 + 反序列化 + 校验，
 * 校验失败抛异常交给上层重试。</p>
 *
 * @author liwu
 */
public final class AgentAnswerParser {

    private final ObjectMapper mapper = JsonMapper.builder()
            .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false)
            .build();

    public static class ParseException extends RuntimeException {
        public ParseException(String message) {
            super(message);
        }
    }

    public AgentAnswer parse(String raw) {
        if (raw == null || raw.isBlank()) {
            throw new ParseException("模型返回为空");
        }
        String json = stripFence(raw.trim());
        AgentAnswer answer;
        try {
            answer = mapper.readValue(json, AgentAnswer.class);
        } catch (Exception e) {
            throw new ParseException("JSON 解析失败: " + e.getMessage());
        }
        validate(answer);
        return answer;
    }

    /** 去掉模型常见的 ```json ... ``` 围栏，以及前后多余说明文字 */
    private static String stripFence(String raw) {
        int start = raw.indexOf('{');
        int end = raw.lastIndexOf('}');
        if (start < 0 || end <= start) {
            return raw;
        }
        return raw.substring(start, end + 1);
    }

    private static void validate(AgentAnswer a) {
        if (a.answer() == null || a.answer().isBlank()) {
            throw new ParseException("answer 不能为空");
        }
        if (a.riskLevel() == null) {
            throw new ParseException("riskLevel 缺失或非法，只能是 LOW/MEDIUM/HIGH");
        }
        if (a.confidence() < 0.0 || a.confidence() > 1.0) {
            throw new ParseException("confidence 必须在 0~1 之间，实际=" + a.confidence());
        }
        if (a.sources() == null) {
            throw new ParseException("sources 不能为 null，无来源请返回 []");
        }
        if (a.sources().size() > 10) {
            throw new ParseException("sources 过多，最多 10 条");
        }
        // 高风险必须转人工：业务规则校验，不是格式校验
        if (a.riskLevel() == AgentAnswer.RiskLevel.HIGH && !a.needHumanReview()) {
            throw new ParseException("riskLevel=HIGH 时 needHumanReview 必须为 true");
        }
    }

    /** 便于 prompt 展示的 schema 说明 */
    public static String schemaDescription() {
        return """
                严格返回如下 JSON，不要 any markdown 围栏，不要任何额外解释：
                {
                  "answer": "面向坐席的回答文本",
                  "sources": ["依据的知识来源", "无来源则空数组"],
                  "riskLevel": "LOW|MEDIUM|HIGH",
                  "confidence": 0.0~1.0 之间的数字,
                  "needHumanReview": true|false
                }
                规则：riskLevel 为 HIGH 时 needHumanReview 必须为 true；
                没有知识库依据时 sources 返回 []，禁止编造来源。
                """;
    }

    public static AgentAnswer fallback(String message) {
        return new AgentAnswer(message, List.of(), AgentAnswer.RiskLevel.HIGH, 0.0, true);
    }
}
