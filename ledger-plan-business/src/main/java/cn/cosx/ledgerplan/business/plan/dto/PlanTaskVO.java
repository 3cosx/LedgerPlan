package cn.cosx.ledgerplan.business.plan.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

public record PlanTaskVO(Long id, String title, LocalDate plannedDate, LocalTime startTime, String location,
                         BigDecimal estimatedCost, String currency, boolean completed) {
}
