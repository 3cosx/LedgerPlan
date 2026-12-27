package cn.cosx.ledgerplan.business.budget.dto.request;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;

public record BudgetAmountRequest(@NotNull @Positive @Digits(integer = 16, fraction = 2) BigDecimal limitAmount) {
}
