package cn.cosx.ledgerplan.business.transaction.dto;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 本月按分类聚合的流水金额。
 */
@Data
public class CategoryStatisticsDTO {

    private Integer type;

    private Long categoryId;

    private String categoryName;

    private BigDecimal amount;
}
