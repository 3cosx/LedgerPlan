package cn.cosx.ledgerplan.business.rpc;

import cn.cosx.ledgerplan.business.budget.service.BudgetService;
import cn.cosx.ledgerplan.client.dto.MonthlyBudgetRpcDTO;
import cn.cosx.ledgerplan.client.service.BudgetRpcService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.validation.annotation.Validated;

import java.math.BigDecimal;
import java.time.YearMonth;

@DubboService(retries = 0)
@Validated
@RequiredArgsConstructor
public class BudgetRpcServiceImpl implements BudgetRpcService {
    private final BudgetService budgetService;

    @Override
    public MonthlyBudgetRpcDTO getMonth(Long userId, Long ledgerId, YearMonth month) {
        var budget = budgetService.getMonth(userId, ledgerId, month);
        var items = budget.items().stream().map(item -> new MonthlyBudgetRpcDTO.Item(
                item.getCategoryId(), item.getParentId(), item.getCategoryName(), item.getLimitAmount(),
                item.getSpentAmount(), item.getRemainingAmount(), item.isExceeded())).toList();
        return new MonthlyBudgetRpcDTO(budget.ledgerId(), budget.month(), budget.currency(), items);
    }

    @Override
    public void setLimit(Long userId, Long ledgerId, YearMonth month, Long categoryId, BigDecimal limitAmount) {
        budgetService.setLimit(userId, ledgerId, month, categoryId, limitAmount);
    }

    @Override
    public void deleteLimit(Long userId, Long ledgerId, YearMonth month, Long categoryId) {
        budgetService.deleteLimit(userId, ledgerId, month, categoryId);
    }
}
