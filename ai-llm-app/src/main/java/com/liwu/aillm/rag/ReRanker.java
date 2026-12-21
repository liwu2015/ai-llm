package com.liwu.aillm.rag;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingMatch;

import java.util.List;

/**
 * 重排器接口：召回之后、送给大模型之前，对候选片段二次排序。
 *
 * <p>为什么需要：向量召回是"粗排"，只用embedding余弦相似度，
 * 对"威胁客户""联系家人"这类关键词命中不敏感，top1 经常错。
 * 重排是"精排"，融合词法信号把真正相关的片段顶到前面。</p>
 *
 * <p>生产可替换为 cross-encoder（如 bge-reranker-v2-m3），
 * 本 demo 用零依赖的词法融合实现，避免本地 DJL 原生库问题。</p>
 *
 * @author liwu
 */
public interface ReRanker {

    /**
     * @param query      原始用户问题
     * @param candidates 向量召回的候选片段（已按语义分数降序）
     * @param topK       重排后保留条数
     */
    List<RankedSegment> rerank(String query, List<EmbeddingMatch<TextSegment>> candidates, int topK);

    /**
     * 重排后的片段：保留原始语义分、词法分、融合分，方便评测和排查。
     */
    record RankedSegment(
            TextSegment segment,
            String source,
            double semanticScore,
            double lexicalScore,
            double finalScore
    ) {
    }
}
