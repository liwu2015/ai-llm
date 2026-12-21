package com.liwu.aillm.tool;

import com.liwu.aillm.rag.ReRanker;
import com.liwu.aillm.rag.ReRanker.RankedSegment;
import dev.langchain4j.agent.tool.Tool;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingStore;
import jakarta.annotation.Resource;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Collectors;

/**
 * RAG 知识检索工具：向量粗排召回 -> 词法融合重排 -> 拼装上下文。
 *
 * @author liwu
 */
@Component
public class RagRetrieveTool {

    /** 粗排召回条数，给重排留足候选 */
    private static final int RECALL_TOP_N = 10;
    /** 重排后送给模型的条数 */
    private static final int FINAL_TOP_K = 3;

    @Resource
    private EmbeddingModel embeddingModel;

    @Resource
    private EmbeddingStore<TextSegment> embeddingStore;

    @Resource
    private ReRanker reRanker;

    /**
     * 最近一次检索命中的知识来源，供可观测性在同一线程内读取。
     * Agent 内部调用工具，service 层拿不到返回值，用 ThreadLocal 传递上下文是最小侵入做法。
     */
    private static final ThreadLocal<List<String>> LAST_SOURCES = new ThreadLocal<>();

    public static List<String> consumeLastSources() {
        List<String> sources = LAST_SOURCES.get();
        LAST_SOURCES.remove();
        return sources == null ? List.of() : sources;
    }

    @Tool("根据用户问题检索催收业务知识库，获取罚息、分期、合规催收规则，回答业务政策类问题必须调用本工具")
    public String searchKnowledge(String question) {
        List<EmbeddingMatch<TextSegment>> candidates = embeddingStore.search(
                        EmbeddingSearchRequest.builder()
                                .queryEmbedding(embeddingModel.embed(question).content())
                                .maxResults(RECALL_TOP_N)
                                .minScore(0.0)   // 粗排放宽，重排负责精排
                                .build()
                ).matches();

        List<RankedSegment> ranked = reRanker.rerank(question, candidates, FINAL_TOP_K);
        LAST_SOURCES.set(ranked.stream().map(RankedSegment::source).toList());

        if (ranked.isEmpty()) {
            return "未检索到相关业务规则";
        }
        return ranked.stream()
                .map(r -> r.segment().text())
                .collect(Collectors.joining("\n====分割线====\n"));
    }
}
