package cn.cosx.ledgerplan.client.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.util.List;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class MonthlyBudgetRpcDTO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private Long ledgerId;
    private String month;
    private String currency;
    private List<Item> items;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Item implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private Long categoryId;
        private Long parentId;
        private String categoryName;
        private BigDecimal limitAmount;
        private BigDecimal spentAmount;
        private BigDecimal remainingAmount;
        private boolean exceeded;
    }
}
