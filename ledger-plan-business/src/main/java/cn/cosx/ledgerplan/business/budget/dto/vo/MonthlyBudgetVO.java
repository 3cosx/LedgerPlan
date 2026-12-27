package cn.cosx.ledgerplan.business.budget.dto.vo;

import java.util.List;

public record MonthlyBudgetVO(Long ledgerId, String month, String currency, List<CategoryBudgetVO> items) {
}
