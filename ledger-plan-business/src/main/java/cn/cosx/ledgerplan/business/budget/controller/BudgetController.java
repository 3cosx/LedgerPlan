package cn.cosx.ledgerplan.business.budget.controller;

import cn.cosx.ledgerplan.business.budget.dto.request.BudgetAmountRequest;
import cn.cosx.ledgerplan.business.budget.dto.vo.MonthlyBudgetVO;
import cn.cosx.ledgerplan.business.budget.service.BudgetService;
import cn.cosx.ledgerplan.common.context.UserContextHolder;
import cn.cosx.ledgerplan.common.tool.Result;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.YearMonth;

@RestController
@RequestMapping("/budget/{ledgerId}/{month}")
@RequiredArgsConstructor
@Validated
public class BudgetController {
    private final BudgetService budgetService;

    @GetMapping
    public Result<MonthlyBudgetVO> getMonth(@PathVariable @Positive Long ledgerId,
                                           @PathVariable @DateTimeFormat(pattern = "uuuu-MM") YearMonth month) {
        return Result.ok(budgetService.getMonth(UserContextHolder.getRequired().userId(), ledgerId, month));
    }

    @PutMapping("/{categoryId}")
    public Result<Void> setLimit(@PathVariable @Positive Long ledgerId,
                                 @PathVariable @DateTimeFormat(pattern = "uuuu-MM") YearMonth month,
                                 @PathVariable @Positive Long categoryId,
                                 @Valid @RequestBody BudgetAmountRequest request) {
        budgetService.setLimit(UserContextHolder.getRequired().userId(), ledgerId, month, categoryId,
                request.limitAmount());
        return Result.ok();
    }

    @DeleteMapping("/{categoryId}")
    public Result<Void> deleteLimit(@PathVariable @Positive Long ledgerId,
                                    @PathVariable @DateTimeFormat(pattern = "uuuu-MM") YearMonth month,
                                    @PathVariable @Positive Long categoryId) {
        budgetService.deleteLimit(UserContextHolder.getRequired().userId(), ledgerId, month, categoryId);
        return Result.ok();
    }
}
