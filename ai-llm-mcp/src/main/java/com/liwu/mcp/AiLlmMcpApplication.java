package com.liwu.mcp;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * 催收业务工具 MCP Server 启动类。
 *
 * <p>只负责把业务能力暴露成 MCP 工具，不调用模型、不维护会话。</p>
 *
 * @author liwu
 */
@SpringBootApplication
@MapperScan("com.liwu.mcp.mapper")
public class AiLlmMcpApplication {

    public static void main(String[] args) {
        SpringApplication.run(AiLlmMcpApplication.class, args);
    }

}
