package com.liwu.aillm.config;

import org.springframework.ai.chat.client.ChatClient;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Spring AI 模型装配说明。
 *
 * <p>本项目 Agent 主体走 LangChain4j（见 {@code CollectionAgentService}），
 * 同时用 {@code SpringAiAgentService} 提供 Spring AI 版同场景实现，用于对比两种抽象：</p>
 * <ul>
 *   <li>Spring AI：ChatClient + Advisor 链，AOP 思想，与 Boot 生态 / 可观测深度集成。</li>
 *   <li>LangChain4j：AiServices 声明式接口 + ToolProvider，函数组合思想，框架无关。</li>
 * </ul>
 *
 * <p>Starter 自动配置提供 {@link ChatClient.Builder}，SpringAiAgentService 直接注入
 * Builder 装配带 Advisor 链的 ChatClient。这里再暴露一个基础 ChatClient bean，
 * 供需要裸调用的简易场景复用，与自动配置共用同一条 Builder 定制链。</p>
 *
 * @author liwu
 */
@Configuration
public class ModelConfiguration {

    @Bean
    public ChatClient chatClient(ChatClient.Builder builder) {
        return builder.build();
    }
}
