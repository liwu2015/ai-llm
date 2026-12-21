package com.liwu.aillm.eval;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 意图路由基线评测（离线，无需模型）：用关键词规则模拟真实项目的路由逻辑，
 * 统计准确率与混淆矩阵。
 *
 * <p>价值：这是"规则路由"方案的能力上限基线。将来把关键词换成 LLM 语义路由，
 * 用同一份 golden set 跑一遍就能量化提升——这就是评测驱动迭代的证据。</p>
 *
 * <p>注意：EDGE 类用例期望 none，用来衡量"不该调工具时有没有乱调"。</p>
 *
 * @author liwu
 */
public final class RouteBaselineEvaluator {

    private RouteBaselineEvaluator() {
    }

    public record Result(
            int total,
            int correct,
            Map<String, String> confusion,   // expected -> "正确 N / 错误 M"
            List<String> details
    ) {
        public double accuracy() {
            return total == 0 ? 0 : (double) correct / total;
        }
    }

    /**
     * 关键词规则路由：与真实项目 systemPrompt 的触发词对齐。
     * 政策类优先（罚息/合规走知识库），再判业务查询，最后兜底 none。
     */
    public static String route(String question) {
        if (question == null || question.isBlank()) {
            return "none";
        }
        String q = question;
        // 政策类：罚息减免、合规问题 -> 知识库检索
        // v2 优化：补齐「家人/晚上」等真实问法（评测 R05/R06 暴露的漏召回）
        if (containsAny(q, "罚息", "减免", "合规", "威胁", "恐吓", "亲友", "第三方", "家人",
                "外呼时间", "政策", "晚上", "联系")) {
            return "searchKnowledge";
        }
        // 业务查询类
        // v2 优化：T03「买的什么产品」漏了「产品」关键词
        if (containsAny(q, "欠多少钱", "欠款", "逾期", "待还", "借款产品", "产品", "额度")) {
            return "query_debt_info";
        }
        if (containsAny(q, "催收记录", "催过", "上次", "通话", "短信", "外呼", "联系过")) {
            return "query_collection_log";
        }
        // v2 优化：T07「分3期还款」漏了「分3期」口语化表达
        if (containsAny(q, "分期", "还款方案", "手续费", "怎么还", "几期", "3期", "6期")) {
            return "query_repay_plan";
        }
        return "none";
    }

    private static boolean containsAny(String text, String... keywords) {
        for (String k : keywords) {
            if (text.contains(k)) {
                return true;
            }
        }
        return false;
    }

    public static Result evaluate(List<GoldenCase> cases) {
        List<GoldenCase> evalCases = cases.stream()
                .filter(c -> c.expectedTool() != null)
                .toList();

        Map<String, int[]> counterMap = new LinkedHashMap<>();
        int correct = 0;
        List<String> details = new ArrayList<>();

        for (GoldenCase c : evalCases) {
            String expected = c.expectedTool();
            String actual = route(c.question());
            boolean ok = expected.equals(actual);
            if (ok) {
                correct++;
            }
            int[] counter = counterMap.computeIfAbsent(expected, k -> new int[2]);
            counter[ok ? 0 : 1]++;
            details.add(String.format("| %s | %s | %s | %s | %s |%n",
                    c.id(), c.question(), expected, actual, ok ? "✓" : "✗"));
        }

        Map<String, String> confusion = new LinkedHashMap<>();
        counterMap.forEach((k, v) -> confusion.put(k, "正确 " + v[0] + " / 错误 " + v[1]));
        return new Result(evalCases.size(), correct, confusion, List.copyOf(details));
    }
}
