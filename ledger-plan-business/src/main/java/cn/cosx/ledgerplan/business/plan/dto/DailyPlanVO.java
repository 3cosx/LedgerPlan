package cn.cosx.ledgerplan.business.plan.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

public record DailyPlanVO(LocalDate date, List<PlanTaskVO> tasks, Map<String, BigDecimal> estimatedTotals,
                          List<TaskExpenseVO> expenses) {
}
