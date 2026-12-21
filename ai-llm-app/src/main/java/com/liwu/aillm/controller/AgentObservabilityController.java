package com.liwu.aillm.controller;

import com.liwu.aillm.auth.AuthInterceptor;
import com.liwu.aillm.observability.AgentObservability;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Agent 可观测性查询接口（需登录）。
 *
 * <p>GET /agent/observability?limit=20 返回累计汇总 + 最近 N 次调用明细。
 * 面试演示：先打几次 /agent/collection/chat，再打这个接口，
 * 当场展示 token 消耗、平均延迟、检索命中和工具调用分布。</p>
 *
 * @author liwu
 */
@RestController
public class AgentObservabilityController {

    @Resource
    private AgentObservability observability;

    @GetMapping("/agent/observability")
    public Map<String, Object> get(
            @RequestAttribute(AuthInterceptor.ATTR_USER_ID) String userId,
            @RequestParam(defaultValue = "20") int limit) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("viewer", userId);
        result.put("summary", observability.summary());
        result.put("recent", observability.recent(limit));
        return result;
    }
}
