package com.liwu.aillm.structured;

import java.util.List;

/**
 * Agent 结构化输出 DTO。
 *
 * <p>让模型直接返回自由文本，下游无法可靠消费——抽取字段、判断是否需人工介入、
 * 统计来源都靠正则猜。用 JSON schema 约束输出，把"模型输出"变成"可校验的接口契约"。</p>
 *
 * @param answer          面向坐席的回答
 * @param sources         依据的知识来源（无知识库依据时为空列表）
 * @param riskLevel       风险等级：LOW / MEDIUM / HIGH
 * @param confidence      模型置信度 0~1
 * @param needHumanReview 是否建议转人工
 *
 * @author liwu
 */
public record AgentAnswer(
        String answer,
        List<String> sources,
        RiskLevel riskLevel,
        double confidence,
        boolean needHumanReview
) {
    public enum RiskLevel {
        LOW, MEDIUM, HIGH
    }
}
