package com.liwu.mcp.entity;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 客户欠款信息。
 *
 * @author liwu
 */
@Data
public class CustomerDebt {

    private Long id;
    private String customerNo;
    private String customerName;
    private String phone;
    private String idCard;
    private BigDecimal totalAmount;
    private BigDecimal remainAmount;
    private Integer overdueDay;
    private String productName;

}
