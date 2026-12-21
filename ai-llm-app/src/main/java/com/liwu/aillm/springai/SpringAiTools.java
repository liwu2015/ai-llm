package com.liwu.aillm.springai;

import org.springframework.ai.tool.annotation.Tool;
import org.springframework.ai.tool.annotation.ToolParam;
import org.springframework.stereotype.Component;

/**
 * Spring AI 版工具集，与 LangChain4j 版 {@code CollectionTools} 同场景。
 *
 * <p>对比点：Spring AI 用 {@link Tool} + {@link ToolParam} 注解声明工具契约，
 * 由 ChatClient 的 ToolCallingAdvisor 自动完成"模型发起 -> 本地执行 -> 结果回灌"循环。
 * 这里用演示数据，重点是展示抽象方式，不依赖 MCP 服务，方便独立启动讲解。</p>
 *
 * @author liwu
 */
@Component
public class SpringAiTools {

    @Tool(description = "输入客户编号，查询该客户的欠款金额、逾期天数与借款产品。" +
            "用户提到客户编号、要查欠款或逾期情况时调用本工具。")
    public String queryDebtInfo(@ToolParam(description = "客户编号，例如 C20260710001") String customerNo) {
        if (customerNo == null || customerNo.isBlank()) {
            return "缺少必填参数 customerNo";
        }
        // 演示数据：手机号、身份证在返回前脱敏，与 MCP 版保持一致的边界意识
        return """
                客户编号：%s
                客户姓名：张*
                联系电话：138****8888
                借款产品：运单贷
                总借款金额：50000元
                剩余待还金额：32000元
                当前逾期天数：12天
                """.formatted(customerNo);
    }

    @Tool(description = "输入客户编号，查询分期还款方案与罚息减免规则。" +
            "用户询问分期方案、每月手续费、罚息减免时调用本工具。")
    public String queryRepayPlan(@ToolParam(description = "客户编号，例如 C20260710001") String customerNo) {
        return """
                客户%s可选还款方案：
                方案1：一次性结清，减免 5%% 逾期罚息
                方案2：分 3 期偿还，每期手续费 0.8%%
                方案3：分 6 期偿还，每期手续费 1.2%%
                """.formatted(customerNo);
    }
}
