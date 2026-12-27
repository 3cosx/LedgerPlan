package cn.cosx.ledgerplan.business.plan.service;

import cn.cosx.ledgerplan.business.plan.dto.PlanTaskRequest;
import cn.cosx.ledgerplan.business.plan.dto.TaskExpenseVO;
import cn.cosx.ledgerplan.business.plan.persistence.PlanTask;
import cn.cosx.ledgerplan.business.plan.persistence.PlanTaskMapper;
import cn.cosx.ledgerplan.common.exception.BizException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlanTaskServiceTest {
    private static final LocalDate DAY = LocalDate.of(2026, 12, 12);

    @Mock
    private PlanTaskMapper taskMapper;
    @InjectMocks
    private PlanTaskService service;

    @Test
    void groupsDailyEstimatesByCurrency() {
        when(taskMapper.listDay(7L, DAY)).thenReturn(List.of(
                task("12.50", "CNY"), task("20.00", "CNY"), task("5.00", "USD"), task(null, null)));

        var plan = service.getDay(7L, DAY, false);

        assertEquals(4, plan.tasks().size());
        assertEquals(Map.of("CNY", new BigDecimal("32.50"), "USD", new BigDecimal("5.00")), plan.estimatedTotals());
        assertEquals(DAY, plan.date());
        assertEquals(List.of(), plan.expenses());
        verify(taskMapper).listDay(7L, DAY);
        verifyNoMoreInteractions(taskMapper);
    }

    @Test
    void keepsActualSpendingSeparateFromEstimates() {
        when(taskMapper.listDay(7L, DAY)).thenReturn(List.of(task("20.00", "USD")));
        var expenses = List.of(new TaskExpenseVO(1L, new BigDecimal("89.60"), "CNY", 2));
        when(taskMapper.listExpenses(7L, DAY)).thenReturn(expenses);

        var plan = service.getDay(7L, DAY, true);

        assertEquals(Map.of("USD", new BigDecimal("20.00")), plan.estimatedTotals());
        assertEquals(expenses, plan.expenses());
    }

    @Test
    void cannotAttachAnExpenseToAnotherUsersOrDeletedTask() {
        assertThrows(BizException.class, () -> service.requireForExpense(7L, 8L));
        verify(taskMapper).findForUpdate(7L, 8L);
    }

    @Test
    void costWithoutCurrencyIsRejectedBeforeWriting() {
        var request = new PlanTaskRequest("午餐", DAY, null, "公司食堂", new BigDecimal("12.50"), null);

        assertThrows(BizException.class, () -> service.create(7L, request, "create-01"));
        verifyNoInteractions(taskMapper);
    }

    @Test
    void completingTaskRequiresOwnership() {
        assertThrows(BizException.class, () -> service.setCompleted(8L, 20L, true));

        verify(taskMapper).findForUpdate(8L, 20L);
        verifyNoMoreInteractions(taskMapper);
    }

    private PlanTask task(String estimate, String currency) {
        PlanTask task = new PlanTask();
        task.setEstimatedCost(estimate == null ? null : new BigDecimal(estimate));
        task.setCurrency(currency);
        return task;
    }
}
