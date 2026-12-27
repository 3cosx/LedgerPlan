package cn.cosx.ledgerplan.business.budget.dto.vo;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class CategoryBudgetVO {
    private Long categoryId;
    private Long parentId;
    private String categoryName;
    private BigDecimal limitAmount;
    private BigDecimal spentAmount;

    public BigDecimal getRemainingAmount() {
        return limitAmount.subtract(spentAmount);
    }

    public boolean isExceeded() {
        return spentAmount.compareTo(limitAmount) > 0;
    }
}
