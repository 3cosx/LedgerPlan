package cn.cosx.ledgerplan.business.plan.dto;

import java.math.BigDecimal;

public record TaskExpenseVO(Long taskId, BigDecimal actualCost, String currency, long transactionCount) {
}
