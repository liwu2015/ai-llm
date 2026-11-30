package com.liwu.mcp.tool;

import com.liwu.mcp.entity.CustomerDebt;
import com.liwu.mcp.mapper.CustomerDebtMapper;
import io.modelcontextprotocol.server.McpStatelessServerFeatures;
import io.modelcontextprotocol.spec.McpSchema;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * 催收业务工具集：欠款查询 / 催收日志 / 还款方案。
 *
 * <p>工具即产品界面：{@code name/description/inputSchema} 是写给模型看的接口文档，
 * 描述里只写“什么时候选我”，返回字段含义由返回文本自描述。</p>
 *
 * @author liwu
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class CollectionTools {

    private static final String ARG_CUSTOMER_NO = "customerNo";

    private final CustomerDebtMapper customerDebtMapper;

    /**
     * 全部工具规格，启动时注册给 MCP Server。
     */
    public List<McpStatelessServerFeatures.SyncToolSpecification> specifications() {
        return List.of(queryDebtInfo(), queryCollectionLog(), queryRepayPlan());
    }

    /**
     * 按客户编号查询欠款、逾期与产品信息。
     */
    private McpStatelessServerFeatures.SyncToolSpecification queryDebtInfo() {
        McpSchema.Tool definition = McpSchema.Tool.builder()
                .name("query_debt_info")
                .description("""
                        输入客户编号，查询该客户的欠款金额、剩余待还、逾期天数与借款产品。
                        返回的手机号、身份证均已脱敏；查无数据时返回“未查询到该客户欠款数据”。
                        用户提到客户编号、要查欠款或逾期情况时调用本工具。""")
                .inputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                ARG_CUSTOMER_NO, Map.of(
                                        "type", "string",
                                        "description", "客户编号，例如 C20260710001")),
                        "required", List.of(ARG_CUSTOMER_NO)))
                .build();
        return new McpStatelessServerFeatures.SyncToolSpecification(definition, (context, request) -> {
            String customerNo = argument(request, ARG_CUSTOMER_NO);
            if (customerNo == null) {
                return fail("缺少必填参数 customerNo");
            }
            log.info("[MCP工具] query_debt_info, customerNo={}", customerNo);
            CustomerDebt debt = customerDebtMapper.selectByCustomerNo(customerNo);
            if (debt == null) {
                return ok("未查询到该客户欠款数据，请核对客户编号");
            }
            return ok(formatDebt(debt));
        });
    }

    /**
     * 查询客户历史催收日志（演示数据，后续可替换为 SLS）。
     */
    private McpStatelessServerFeatures.SyncToolSpecification queryCollectionLog() {
        McpSchema.Tool definition = McpSchema.Tool.builder()
                .name("query_collection_log")
                .description("""
                        输入客户编号，查询该客户历史的外呼、短信、系统逾期提醒等催收记录。
                        用户询问“催过几次”“有没有联系过”“上次通话说了什么”时调用本工具。""")
                .inputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                ARG_CUSTOMER_NO, Map.of(
                                        "type", "string",
                                        "description", "客户编号，例如 C20260710001")),
                        "required", List.of(ARG_CUSTOMER_NO)))
                .build();
        return new McpStatelessServerFeatures.SyncToolSpecification(definition, (context, request) -> {
            String customerNo = argument(request, ARG_CUSTOMER_NO);
            if (customerNo == null) {
                return fail("缺少必填参数 customerNo");
            }
            log.info("[MCP工具] query_collection_log, customerNo={}", customerNo);
            return ok("""
                    【客户%s催收日志】
                    1. 2026-07-05 人工外呼，客户承诺 7 日内还款，通话时长 180 秒
                    2. 2026-07-07 短信催收推送，客户已读未回复
                    3. 2026-07-09 系统自动逾期提醒，接口调用耗时 162ms
                    """.formatted(customerNo));
        });
    }

    /**
     * 查询分期还款方案与罚息规则。
     */
    private McpStatelessServerFeatures.SyncToolSpecification queryRepayPlan() {
        McpSchema.Tool definition = McpSchema.Tool.builder()
                .name("query_repay_plan")
                .description("""
                        输入客户编号，查询该客户可选择的还款方案与分期手续费规则。
                        用户询问分期方案、每月手续费、如何还款时调用本工具。""")
                .inputSchema(Map.of(
                        "type", "object",
                        "properties", Map.of(
                                ARG_CUSTOMER_NO, Map.of(
                                        "type", "string",
                                        "description", "客户编号，例如 C20260710001")),
                        "required", List.of(ARG_CUSTOMER_NO)))
                .build();
        return new McpStatelessServerFeatures.SyncToolSpecification(definition, (context, request) -> {
            String customerNo = argument(request, ARG_CUSTOMER_NO);
            if (customerNo == null) {
                return fail("缺少必填参数 customerNo");
            }
            log.info("[MCP工具] query_repay_plan, customerNo={}", customerNo);
            return ok("""
                    客户%s可选还款方案：
                    方案1：一次性结清，减免 5%% 逾期罚息
                    方案2：分 3 期偿还，每期手续费 0.8%%
                    方案3：分 6 期偿还，每期手续费 1.2%%
                    """.formatted(customerNo));
        });
    }

    /**
     * 组装欠款信息文本，手机号与身份证脱敏。
     */
    private static String formatDebt(CustomerDebt debt) {
        return """
                客户编号：%s
                客户姓名：%s
                联系电话：%s
                身份证：%s
                借款产品：%s
                总借款金额：%s元
                剩余待还金额：%s元
                当前逾期天数：%d天
                """.formatted(
                debt.getCustomerNo(),
                debt.getCustomerName(),
                maskPhone(debt.getPhone()),
                maskIdCard(debt.getIdCard()),
                debt.getProductName(),
                debt.getTotalAmount(),
                debt.getRemainAmount(),
                debt.getOverdueDay() == null ? 0 : debt.getOverdueDay());
    }

    /**
     * 从工具入参中取字符串参数，缺失或空白返回 null。
     */
    private static String argument(McpSchema.CallToolRequest request, String name) {
        Map<String, Object> arguments = request.arguments();
        if (arguments == null) {
            return null;
        }
        Object value = arguments.get(name);
        if (value == null) {
            return null;
        }
        String text = String.valueOf(value).trim();
        return text.isEmpty() ? null : text;
    }

    /**
     * 手机号脱敏：保留前 3 位与后 4 位，长度不足返回空串。
     */
    private static String maskPhone(String phone) {
        if (phone == null || phone.length() < 7) {
            return "";
        }
        return phone.substring(0, 3) + "****" + phone.substring(phone.length() - 4);
    }

    /**
     * 身份证脱敏：保留前 6 位与后 4 位，长度不足返回空串。
     */
    private static String maskIdCard(String idCard) {
        if (idCard == null || idCard.length() < 10) {
            return "";
        }
        return idCard.substring(0, 6) + "********" + idCard.substring(idCard.length() - 4);
    }

    private static McpSchema.CallToolResult ok(String text) {
        return McpSchema.CallToolResult.builder()
                .addTextContent(text)
                .isError(false)
                .build();
    }

    private static McpSchema.CallToolResult fail(String message) {
        return McpSchema.CallToolResult.builder()
                .addTextContent(message)
                .isError(true)
                .build();
    }

}
