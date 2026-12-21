package com.liwu.aillm.rag;

import dev.langchain4j.data.segment.TextSegment;
import dev.langchain4j.store.embedding.EmbeddingMatch;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 语义 + IDF 加权词法融合重排器（零外部依赖，可离线跑）。
 *
 * <p>打分公式：final = W_SEM * 原始语义分 + W_LEX * IDF加权词法覆盖率</p>
 * <ul>
 *   <li>语义分来自 embedding 余弦相似度，捕捉同义表达；</li>
 *   <li>词法分用中文 bigram + IDF 加权："威胁""第三方亲友"这类只在某一篇文档出现的
 *       高区分度词，命中即大幅加分；"罚息"这种多篇都有的词权重自动降低；</li>
 *   <li>刻意不做语义归一化：min-max 会把第一名拉到 1.0、放大差距，压过词法信号。</li>
 * </ul>
 *
 * <p>面试可讲：这是召回后的精排层，生产通常换 cross-encoder 做 query-doc 交互编码，
 * 但"用更贵的模型只重排 topN"的成本/效果折中思路一致。</p>
 *
 * @author liwu
 */
public final class LexicalReRanker implements ReRanker {

    private static final double W_SEMANTIC = 0.40;
    private static final double W_LEXICAL = 0.60;

    /** 中文 bigram：连续两个汉字 */
    private static final Pattern BIGRAM = Pattern.compile("[\\u4e00-\\u9fff]{2}");
    /** 英文/数字 token，兜住"5%""8~15天"这类表达 */
    private static final Pattern ALNUM = Pattern.compile("[a-zA-Z0-9]+");

    @Override
    public List<RankedSegment> rerank(String query, List<EmbeddingMatch<TextSegment>> candidates, int topK) {
        if (candidates == null || candidates.isEmpty()) {
            return List.of();
        }
        Set<String> queryTerms = tokenize(query);

        // 先算每个词的文档频率，用于 IDF 加权
        List<Set<String>> docTerms = new ArrayList<>();
        Map<String, Integer> docFreq = new HashMap<>();
        for (EmbeddingMatch<TextSegment> match : candidates) {
            Set<String> terms = tokenize(match.embedded().text());
            docTerms.add(terms);
            for (String t : terms) {
                docFreq.merge(t, 1, Integer::sum);
            }
        }
        Map<String, Double> idf = new HashMap<>();
        for (String t : queryTerms) {
            int df = docFreq.getOrDefault(t, 0);
            idf.put(t, Math.log((double) (candidates.size() + 1) / (df + 1)) + 1.0);
        }

        List<RankedSegment> ranked = new ArrayList<>();
        for (int i = 0; i < candidates.size(); i++) {
            EmbeddingMatch<TextSegment> match = candidates.get(i);
            TextSegment seg = match.embedded();
            double lexical = idfCoverage(queryTerms, idf, docTerms.get(i));
            double finalScore = W_SEMANTIC * match.score() + W_LEXICAL * lexical;
            ranked.add(new RankedSegment(
                    seg,
                    seg.metadata().getString("source"),
                    match.score(),
                    lexical,
                    finalScore
            ));
        }

        return ranked.stream()
                .sorted(Comparator.comparingDouble(RankedSegment::finalScore).reversed())
                .limit(topK)
                .toList();
    }

    /** 中文 bigram 滑动窗口 + 英文数字 token 去重 */
    private static Set<String> tokenize(String text) {
        Set<String> terms = new HashSet<>();
        if (text == null || text.isBlank()) {
            return terms;
        }
        for (int i = 0; i + 1 < text.length(); i++) {
            char a = text.charAt(i);
            char b = text.charAt(i + 1);
            if (isChinese(a) && isChinese(b)) {
                terms.add("" + a + b);
            }
        }
        Matcher alnum = ALNUM.matcher(text);
        while (alnum.find()) {
            terms.add(alnum.group().toLowerCase());
        }
        return terms;
    }

    private static boolean isChinese(char c) {
        return c >= '\u4e00' && c <= '\u9fff';
    }

    /** query term 命中文档的 IDF 权重之和 / query 全部 term 的 IDF 权重之和 */
    private static double idfCoverage(Set<String> queryTerms, Map<String, Double> idf, Set<String> docTerms) {
        if (queryTerms.isEmpty()) {
            return 0.0;
        }
        double total = 0.0;
        double hit = 0.0;
        for (String t : queryTerms) {
            double w = idf.getOrDefault(t, 1.0);
            total += w;
            if (docTerms.contains(t)) {
                hit += w;
            }
        }
        return total == 0.0 ? 0.0 : hit / total;
    }
}
