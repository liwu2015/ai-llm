package com.liwu.aillm.eval;

import com.liwu.aillm.rag.ReRanker;
import com.liwu.aillm.rag.ReRanker.RankedSegment;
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
 * <p>同一份向量库、同一批用例，跑两遍——重排前（纯向量召回）vs 重排后（语义+词法融合），
 * 直接量化重排带来的 hit@1 提升，这是评测驱动迭代的证据。</p>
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
            int hit1, int hit3, double mrr, double avgTop1Score, String details,
            int baseHit1, int baseHit3, double baseMrr, String baseDetails
    ) {
        public double hit1Rate() {
            return total == 0 ? 0 : (double) hit1 / total;
        }

        public double hit3Rate() {
            return total == 0 ? 0 : (double) hit3 / total;
        }

        public double baseHit1Rate() {
            return total == 0 ? 0 : (double) baseHit1 / total;
        }

        public double baseHit3Rate() {
            return total == 0 ? 0 : (double) baseHit3 / total;
        }
    }

    public static Result evaluate(List<GoldenCase> cases, EmbeddingModel embeddingModel, ReRanker reRanker) {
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

        int hit1 = 0, hit3 = 0, baseHit1 = 0, baseHit3 = 0;
        double reciprocalRankSum = 0.0, baseReciprocalRankSum = 0.0;
        double top1ScoreSum = 0.0;
        StringBuilder details = new StringBuilder();
        StringBuilder baseDetails = new StringBuilder();

        for (GoldenCase c : ragCases) {
            List<EmbeddingMatch<TextSegment>> matches = store.search(
                    EmbeddingSearchRequest.builder()
                            .queryEmbedding(embeddingModel.embed(c.question()).content())
                            .maxResults(10)
                            .minScore(0.0)
                            .build()).matches();

            // 基线：纯向量召回 top3
            List<String> baseSources = matches.stream()
                    .limit(TOP_K)
                    .map(m -> m.embedded().metadata().getString(META_SOURCE))
                    .toList();
            int baseRank = findRank(baseSources, c.expectedSource());
            if (baseRank == 1) baseHit1++;
            if (baseRank >= 1 && baseRank <= TOP_K) baseHit3++;
            baseReciprocalRankSum += baseRank == 0 ? 0.0 : 1.0 / baseRank;
            baseDetails.append(String.format("| %s | %s | %s | %s |%n",
                    c.id(), c.question(), c.expectedSource(),
                    baseRank == 0 ? "未命中" : "top" + baseRank));

            // 重排后：语义 + 词法融合
            List<RankedSegment> ranked = reRanker.rerank(c.question(), matches, TOP_K);
            List<String> sources = ranked.stream().map(RankedSegment::source).toList();
            int rank = findRank(sources, c.expectedSource());
            if (rank == 1) hit1++;
            if (rank >= 1 && rank <= TOP_K) hit3++;
            reciprocalRankSum += rank == 0 ? 0.0 : 1.0 / rank;
            double top1Score = matches.isEmpty() ? 0.0 : matches.get(0).score();
            top1ScoreSum += top1Score;

            String rerankScores = ranked.stream()
                    .map(r -> r.source() + "=" + String.format("%.3f", r.finalScore()))
                    .reduce((a, b) -> a + ", " + b).orElse("-");
            details.append(String.format("| %s | %s | %s | %s | %.4f | %s |%n",
                    c.id(), c.question(), c.expectedSource(),
                    rank == 0 ? "未命中" : "top" + rank, top1Score, rerankScores));
        }

        int n = ragCases.size();
        return new Result(n, hit1, hit3,
                n == 0 ? 0 : reciprocalRankSum / n,
                n == 0 ? 0 : top1ScoreSum / n,
                details.toString(),
                baseHit1, baseHit3,
                n == 0 ? 0 : baseReciprocalRankSum / n,
                baseDetails.toString());
    }

    private static int findRank(List<String> sources, String expectedSource) {
        for (int i = 0; i < sources.size(); i++) {
            if (Objects.equals(sources.get(i), expectedSource)) {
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
