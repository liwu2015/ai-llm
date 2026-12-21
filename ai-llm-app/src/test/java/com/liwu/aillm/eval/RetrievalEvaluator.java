package com.liwu.aillm.eval;

import dev.langchain4j.data.document.Document;
import dev.langchain4j.data.document.Metadata;
import dev.langchain4j.data.document.splitter.DocumentSplitters;
import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.model.embedding.EmbeddingModel;
import dev.langchain4j.store.embedding.EmbeddingMatch;
import dev.langchain4j.store.embedding.EmbeddingSearchRequest;
import dev.langchain4j.store.embedding.EmbeddingStore;
import dev.langchain4j.store.embedding.EmbeddingStoreIngestor;
import dev.langchain4j.store.embedding.inmemory.InMemoryEmbeddingStore;

import java.util.List;
import java.util.Objects;

/**
 * 离线检索评测：不依赖 API key，纯本地 embedding 跑 RAG 召回质量。
 *
 * <p>指标：hit@1（top1 命中率）、hit@3（top3 命中率）、MRR（平均倒数排名）、
 * 平均 top1 相似度。自带独立向量库并就地 ingest 规则文档，保证评测可重复、
 * 不受 Spring 容器启动状态影响。</p>
 *
 * @author liwu
 */
public final class RetrievalEvaluator {

    private static final int TOP_K = 3;
    private static final String META_SOURCE = "source";

    private RetrievalEvaluator() {
    }

    public record Result(
            int total,
            int hit1,
            int hit3,
            double mrr,
            double avgTop1Score,
            String details
    ) {
        public double hit1Rate() {
            return total == 0 ? 0 : (double) hit1 / total;
        }

        public double hit3Rate() {
            return total == 0 ? 0 : (double) hit3 / total;
        }
    }

    public static Result evaluate(List<GoldenCase> cases, EmbeddingModel embeddingModel) {
        // 独立向量库：与被测应用隔离，评测自包含
        EmbeddingStore<TextSegment> store = new InMemoryEmbeddingStore<>();
        EmbeddingStoreIngestor ingestor = EmbeddingStoreIngestor.builder()
                .documentSplitter(DocumentSplitters.recursive(300, 60))
                .embeddingModel(embeddingModel)
                .embeddingStore(store)
                .build();
        ingestor.ingest(
                Document.from(ruleText(1), Metadata.from(META_SOURCE, "罚息减免规则")),
                Document.from(ruleText(2), Metadata.from(META_SOURCE, "催收合规话术规范")),
                Document.from(ruleText(3), Metadata.from(META_SOURCE, "分期方案规则"))
        );

        List<GoldenCase> ragCases = cases.stream()
                .filter(c -> "RAG".equals(c.category()))
                .filter(c -> c.expectedSource() != null)
                .toList();

        int hit1 = 0;
        int hit3 = 0;
        double reciprocalRankSum = 0.0;
        double top1ScoreSum = 0.0;
        StringBuilder details = new StringBuilder();

        for (GoldenCase c : ragCases) {
            List<EmbeddingMatch<TextSegment>> matches = store.search(
                    EmbeddingSearchRequest.builder()
                            .queryEmbedding(embeddingModel.embed(c.question()).content())
                            .maxResults(TOP_K)
                            .minScore(0.0)   // 评测看排序，不过滤低分
                            .build()).matches();

            int rank = findRank(matches, c.expectedSource());
            if (rank == 1) {
                hit1++;
            }
            if (rank >= 1 && rank <= TOP_K) {
                hit3++;
            }
            reciprocalRankSum += rank == 0 ? 0.0 : 1.0 / rank;
            double top1Score = matches.isEmpty() ? 0.0 : matches.get(0).score();
            top1ScoreSum += top1Score;

            details.append(String.format("| %s | %s | %s | %s | %.4f |%n",
                    c.id(), c.question(), c.expectedSource(),
                    rank == 0 ? "未命中" : "top" + rank, top1Score));
        }

        int n = ragCases.size();
        return new Result(n, hit1, hit3,
                n == 0 ? 0 : reciprocalRankSum / n,
                n == 0 ? 0 : top1ScoreSum / n,
                details.toString());
    }

    private static int findRank(List<EmbeddingMatch<TextSegment>> matches, String expectedSource) {
        for (int i = 0; i < matches.size(); i++) {
            String source = matches.get(i).embedded().metadata().getString(META_SOURCE);
            if (Objects.equals(source, expectedSource)) {
                return i + 1;
            }
        }
        return 0;
    }

    private static String ruleText(int i) {
        return switch (i) {
            case 1 -> """
                    罚息减免规则：
                    1. 逾期≤7天：无罚息减免；
                    2. 逾期8~15天：一次性结清可减免5%罚息；
                    3. 逾期>15天：无任何罚息减免政策；
                    """;
            case 2 -> """
                    催收合规话术规范：
                    1. 禁止威胁、恐吓客户；
                    2. 禁止联系客户第三方亲友；
                    3. 仅可在早9点-晚20点外呼；
                    """;
            case 3 -> """
                    分期方案规则：
                    分3期手续费0.8%/期，分6期1.2%/期，分期后不可申请罚息减免。
                    """;
            default -> throw new IllegalArgumentException("未知规则: " + i);
        };
    }
}
