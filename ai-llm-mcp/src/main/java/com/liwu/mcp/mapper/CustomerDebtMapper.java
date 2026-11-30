package com.liwu.mcp.mapper;

import com.liwu.mcp.entity.CustomerDebt;
import org.apache.ibatis.annotations.Param;

/**
 * 客户欠款查询。
 *
 * @author liwu
 */
public interface CustomerDebtMapper {

    /**
     * 按客户编号查询欠款信息。
     *
     * @param customerNo 客户编号
     * @return 欠款信息，不存在返回 null
     */
    CustomerDebt selectByCustomerNo(@Param("customerNo") String customerNo);

}
