package com.liwu.aillm.controller;

import com.liwu.aillm.auth.AuthInterceptor;
import com.liwu.aillm.service.CollectionAgentService;
import com.liwu.aillm.springai.SpringAiAgentService;
import com.liwu.aillm.structured.AgentAnswer;
import com.liwu.aillm.structured.StructuredAgentService;
import jakarta.annotation.Resource;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * @Author: liwu
 * @Description:
 * @Date: Create in 17:11 2026/7/10
 */
@RestController
public class CollectionAgentController {

    @Resource
    private CollectionAgentService collectionAgentService;

    @Resource
    private SpringAiAgentService springAiAgentService;

    @Resource
    private StructuredAgentService structuredAgentService;

    /**
     * 催收代理聊天接口（需登录，Header 带 Authorization: Bearer token）
     * http://127.0.0.1:8080/agent/collection/chat?sessionId=u1001&question=C20260710001逾期12天一次性结清有罚息减免吗
     *
     * @param userId    当前登录用户，由鉴权拦截器写入，前端不可传
     * @param sessionId 会话标识，同一用户多轮对话传同一值；不传则按一次性会话处理
     * @param question  用户问题
     * @return 代理回答
     */
    @GetMapping("/agent/collection/chat")
    public String chat(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) String userId,
                       @RequestParam(required = false) String sessionId,
                       @RequestParam String question) {
        return collectionAgentService.chat(userId, sessionId, question);
    }

    /**
     * Spring AI 版同场景 Agent，用于与 LangChain4j 版对比。
     * 同样接白名单鉴权、同样的会话隔离语义，抽象方式不同（Advisor 链 vs AiServices）。
     * http://127.0.0.1:8080/agent/collection/spring-ai/chat?sessionId=s1&question=C20260710001逾期12天能减免罚息吗
     */
    @GetMapping("/agent/collection/spring-ai/chat")
    public String springAiChat(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) String userId,
                               @RequestParam(required = false) String sessionId,
                               @RequestParam String question) {
        return springAiAgentService.chat(userId, sessionId, question);
    }

    /**
     * 结构化输出版接口：返回 JSON DTO 而非裸文本，校验失败自动重试。
     * http://127.0.0.1:8080/agent/collection/structured/chat?question=C20260710001逾期12天能减免罚息吗
     */
    @GetMapping("/agent/collection/structured/chat")
    public AgentAnswer structuredChat(@RequestAttribute(AuthInterceptor.ATTR_USER_ID) String userId,
                                      @RequestParam String question) {
        return structuredAgentService.chat(userId, question);
    }
}
