package cn.cosx.ledgerplan.client.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class DailyPlanRpcDTO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private LocalDate date;
    private List<PlanTaskRpcDTO> tasks;
    private Map<String, BigDecimal> estimatedTotals;
    private List<Expense> expenses;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Expense implements Serializable {
        @Serial
        private static final long serialVersionUID = 1L;

        private Long taskId;
        private BigDecimal actualCost;
        private String currency;
        private long transactionCount;
    }
}
