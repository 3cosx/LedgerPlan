package cn.cosx.ledgerplan.business.ledger.dto.vo;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 本月某个分类的金额与占比。
 */
@Data
public class CategoryStatisticsVO {

    private Integer type;

    private Long categoryId;

    private String categoryName;

    private BigDecimal amount;

    /**
     * 占同类型本月金额的百分比，保留两位小数。
     */
    private BigDecimal percentage;
}
