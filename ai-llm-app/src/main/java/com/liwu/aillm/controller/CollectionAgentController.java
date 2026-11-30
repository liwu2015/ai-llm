package com.liwu.aillm.controller;

import com.liwu.aillm.auth.AuthInterceptor;
import com.liwu.aillm.service.CollectionAgentService;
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
}
