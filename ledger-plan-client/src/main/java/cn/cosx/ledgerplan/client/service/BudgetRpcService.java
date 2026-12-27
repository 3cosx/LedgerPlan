package cn.cosx.ledgerplan.client.service;

import cn.cosx.ledgerplan.client.dto.MonthlyBudgetRpcDTO;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.YearMonth;

public interface BudgetRpcService {
    MonthlyBudgetRpcDTO getMonth(@NotNull @Positive Long userId, @NotNull @Positive Long ledgerId,
                                 @NotNull YearMonth month);

    void setLimit(@NotNull @Positive Long userId, @NotNull @Positive Long ledgerId, @NotNull YearMonth month,
                  @NotNull @Positive Long categoryId, @NotNull @Positive @Digits(integer = 16, fraction = 2) BigDecimal limitAmount);

    void deleteLimit(@NotNull @Positive Long userId, @NotNull @Positive Long ledgerId, @NotNull YearMonth month,
                     @NotNull @Positive Long categoryId);
}
