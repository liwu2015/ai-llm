package com.liwu.aillm.observability;

import org.springframework.stereotype.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Agent 调用观测中心：内存环形缓冲 + 原子计数器。
 *
 * <p>生产替换为 Prometheus + OpenTelemetry + 日志检索即可，接口不变。
 * 这里用纯内存实现，理由是 demo 不依赖外部组件，但观测维度（token/延迟/命中/工具）
 * 与生产完全一致——面试讲治理思路时拿这里的字段逐个说。</p>
 *
 * @author liwu
 */
@Component
public class AgentObservability {

    private static final int MAX_RECENT = 100;

    private final Deque<AgentInvocation> recent = new ArrayDeque<>();
    private final AtomicLong totalCalls = new AtomicLong();
    private final AtomicLong failedCalls = new AtomicLong();
    private final AtomicLong inputTokens = new AtomicLong();
    private final AtomicLong outputTokens = new AtomicLong();
    private final AtomicLong latencySumMs = new AtomicLong();
    private final Map<String, AtomicLong> callsByFramework = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> toolCalls = new ConcurrentHashMap<>();
    private final Map<String, AtomicLong> sourceHits = new ConcurrentHashMap<>();

    public void record(AgentInvocation invocation) {
        totalCalls.incrementAndGet();
        if (!invocation.success()) {
            failedCalls.incrementAndGet();
        }
        inputTokens.addAndGet(invocation.inputTokens());
        outputTokens.addAndGet(invocation.outputTokens());
        latencySumMs.addAndGet(invocation.latencyMs());
        callsByFramework.computeIfAbsent(invocation.framework(), k -> new AtomicLong()).incrementAndGet();
        invocation.tools().forEach(t -> toolCalls.computeIfAbsent(t, k -> new AtomicLong()).incrementAndGet());
        invocation.sources().forEach(s -> sourceHits.computeIfAbsent(s, k -> new AtomicLong()).incrementAndGet());

        synchronized (recent) {
            recent.addLast(invocation);
            while (recent.size() > MAX_RECENT) {
                recent.removeFirst();
            }
        }
    }

    /** 汇总视图：面试讲成本治理时直接看这张表 */
    public Map<String, Object> summary() {
        long total = totalCalls.get();
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalCalls", total);
        result.put("failedCalls", failedCalls.get());
        result.put("successRate", total == 0 ? 1.0 : (double) (total - failedCalls.get()) / total);
        result.put("inputTokens", inputTokens.get());
        result.put("outputTokens", outputTokens.get());
        result.put("totalTokens", inputTokens.get() + outputTokens.get());
        result.put("avgInputTokens", total == 0 ? 0 : (double) inputTokens.get() / total);
        result.put("avgOutputTokens", total == 0 ? 0 : (double) outputTokens.get() / total);
        result.put("avgLatencyMs", total == 0 ? 0 : (double) latencySumMs.get() / total);
        result.put("callsByFramework", snapshot(callsByFramework));
        result.put("toolCalls", snapshot(toolCalls));
        result.put("sourceHits", snapshot(sourceHits));
        return result;
    }

    public List<AgentInvocation> recent(int limit) {
        synchronized (recent) {
            List<AgentInvocation> all = new ArrayList<>(recent);
            int from = Math.max(0, all.size() - Math.max(0, limit));
            return List.copyOf(all.subList(from, all.size()));
        }
    }

    private static Map<String, Long> snapshot(Map<String, AtomicLong> source) {
        Map<String, Long> result = new HashMap<>();
        source.forEach((k, v) -> result.put(k, v.get()));
        return result;
    }
}
