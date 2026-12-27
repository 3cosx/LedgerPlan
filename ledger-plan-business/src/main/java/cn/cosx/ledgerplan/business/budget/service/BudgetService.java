package cn.cosx.ledgerplan.business.budget.service;

import cn.cosx.ledgerplan.business.budget.domain.mapper.BudgetMapper;
import cn.cosx.ledgerplan.business.budget.dto.vo.MonthlyBudgetVO;
import cn.cosx.ledgerplan.business.category.domain.entity.Category;
import cn.cosx.ledgerplan.business.category.domain.service.CategoryService;
import cn.cosx.ledgerplan.business.ledger.domain.entity.Ledger;
import cn.cosx.ledgerplan.business.ledger.domain.service.LedgerService;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class BudgetService {
    private static final int EXPENSE = 2;
    private static final YearMonth FIRST_MONTH = YearMonth.of(1000, 1);
    private static final YearMonth LAST_MONTH = YearMonth.of(9999, 11);

    private final LedgerService ledgerService;
    private final CategoryService categoryService;
    private final BudgetMapper budgetMapper;

    @Transactional(readOnly = true)
    public MonthlyBudgetVO getMonth(Long userId, Long ledgerId, YearMonth month) {
        LocalDate monthStart = getMonthStart(month);
        Ledger ledger = ledgerService.getRequiredLedger(userId, ledgerId);
        return new MonthlyBudgetVO(ledgerId, month.toString(), ledger.getCurrency(),
                budgetMapper.listProgress(ledgerId, monthStart, monthStart.plusMonths(1)));
    }

    @Transactional
    public void setLimit(Long userId, Long ledgerId, YearMonth month, Long categoryId, BigDecimal limitAmount) {
        LocalDate monthStart = getMonthStart(month);
        ledgerService.getRequiredLedgerForUpdate(userId, ledgerId);
        Category category = categoryService.getRequiredForUpdate(ledgerId, categoryId);
        if (!Objects.equals(category.getType(), EXPENSE)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "只有支出分类可以设置预算");
        }
        budgetMapper.saveLimit(ledgerId, monthStart, categoryId, limitAmount);
    }

    @Transactional
    public void deleteLimit(Long userId, Long ledgerId, YearMonth month, Long categoryId) {
        LocalDate monthStart = getMonthStart(month);
        ledgerService.getRequiredLedgerForUpdate(userId, ledgerId);
        budgetMapper.deleteLimit(ledgerId, monthStart, categoryId);
    }

    private LocalDate getMonthStart(YearMonth month) {
        if (month.isBefore(FIRST_MONTH) || month.isAfter(LAST_MONTH)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "预算月份必须在 1000-01 至 9999-11 之间");
        }
        return month.atDay(1);
    }
}
