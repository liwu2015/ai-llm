package com.liwu.aillm.eval;

import java.util.List;

/**
 * Golden set 中的一条标注用例。
 *
 * @param id             用例编号
 * @param category       RAG / TOOL / EDGE
 * @param question       用户问题
 * @param expectedSource RAG 类：期望命中的知识片段 source 标签
 * @param expectedTool   TOOL/EDGE 类：期望路由到的工具（none 表示不应调工具）
 * @param keyPoints      答案应覆盖的要点（端到端评测用）
 * @param note           备注
 *
 * @author liwu
 */
public record GoldenCase(
        String id,
        String category,
        String question,
        String expectedSource,
        String expectedTool,
        List<String> keyPoints,
        String note
) {
}
