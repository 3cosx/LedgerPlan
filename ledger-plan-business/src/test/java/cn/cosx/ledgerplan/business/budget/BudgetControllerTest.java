package cn.cosx.ledgerplan.business.budget;

import cn.cosx.ledgerplan.business.budget.controller.BudgetController;
import cn.cosx.ledgerplan.business.budget.domain.mapper.BudgetMapper;
import cn.cosx.ledgerplan.business.budget.dto.vo.CategoryBudgetVO;
import cn.cosx.ledgerplan.business.budget.service.BudgetService;
import cn.cosx.ledgerplan.business.category.domain.entity.Category;
import cn.cosx.ledgerplan.business.category.domain.service.CategoryService;
import cn.cosx.ledgerplan.business.ledger.domain.entity.Ledger;
import cn.cosx.ledgerplan.business.ledger.domain.service.LedgerService;
import cn.cosx.ledgerplan.common.context.UserContext;
import cn.cosx.ledgerplan.common.context.UserContextHolder;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import cn.cosx.ledgerplan.common.tool.GlobalExceptionHandler;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class BudgetControllerTest {
    private static final LocalDate MONTH_START = LocalDate.of(2026, 12, 1);
    private static final String MONTH_URL = "/budget/20/2026-12";
    private static final String CATEGORY_URL = MONTH_URL + "/30";
    private static final String VALID_BODY = "{\"limitAmount\":100.00}";

    private final LedgerService ledgerService = mock(LedgerService.class);
    private final CategoryService categoryService = mock(CategoryService.class);
    private final BudgetMapper budgetMapper = mock(BudgetMapper.class);
    private final MockMvc mvc = MockMvcBuilders.standaloneSetup(
                    new BudgetController(new BudgetService(ledgerService, categoryService, budgetMapper)))
            .setControllerAdvice(new GlobalExceptionHandler())
            .build();

    @BeforeEach
    void setUser() {
        UserContextHolder.set(new UserContext(10L, null, Set.of(), Set.of("plan:manage")));
    }

    @AfterEach
    void clearUser() {
        UserContextHolder.clear();
    }

    @Test
    void readsLedgerAndReportsOverspending() throws Exception {
        Ledger ledger = new Ledger();
        ledger.setCurrency("CNY");
        when(ledgerService.getRequiredLedger(10L, 20L)).thenReturn(ledger);
        CategoryBudgetVO item = new CategoryBudgetVO();
        item.setCategoryId(30L);
        item.setCategoryName("餐饮");
        item.setLimitAmount(new BigDecimal("100.00"));
        item.setSpentAmount(new BigDecimal("125.50"));
        when(budgetMapper.listProgress(20L, MONTH_START, MONTH_START.plusMonths(1))).thenReturn(List.of(item));

        mvc.perform(get(MONTH_URL))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.month").value("2026-12"))
                .andExpect(jsonPath("$.data.currency").value("CNY"))
                .andExpect(jsonPath("$.data.items[0].remainingAmount").value(-25.5))
                .andExpect(jsonPath("$.data.items[0].exceeded").value(true));
    }

    @Test
    void setsAndRemovesExpenseLimit() throws Exception {
        Category category = new Category();
        category.setType(2);
        when(categoryService.getRequiredForUpdate(20L, 30L)).thenReturn(category);

        mvc.perform(put(CATEGORY_URL).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isOk());
        mvc.perform(delete(CATEGORY_URL)).andExpect(status().isOk());
        verify(budgetMapper).saveLimit(20L, MONTH_START, 30L, new BigDecimal("100.00"));
        verify(budgetMapper).deleteLimit(20L, MONTH_START, 30L);
    }

    @Test
    void rejectsWritesToForeignLedger() throws Exception {
        doThrow(new BizException(CommonErrorCode.NOT_FOUND, "账本不存在"))
                .when(ledgerService).getRequiredLedgerForUpdate(10L, 20L);

        mvc.perform(put(CATEGORY_URL).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isNotFound());
        mvc.perform(delete(CATEGORY_URL)).andExpect(status().isNotFound());
        verifyNoInteractions(categoryService, budgetMapper);
    }

    @Test
    void rejectsIncomeCategory() throws Exception {
        Category category = new Category();
        category.setType(1);
        when(categoryService.getRequiredForUpdate(20L, 30L)).thenReturn(category);

        mvc.perform(put(CATEGORY_URL).contentType(MediaType.APPLICATION_JSON).content(VALID_BODY))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(budgetMapper);
    }

    @Test
    void rejectsForeignLedgerBeforeQueryingBudgets() throws Exception {
        when(ledgerService.getRequiredLedger(10L, 20L))
                .thenThrow(new BizException(CommonErrorCode.NOT_FOUND, "账本不存在"));

        mvc.perform(get(MONTH_URL)).andExpect(status().isNotFound());
        verifyNoInteractions(budgetMapper);
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{\"limitAmount\":0}", "{\"limitAmount\":1.001}"})
    void rejectsInvalidAmount(String body) throws Exception {
        mvc.perform(put(CATEGORY_URL).contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(ledgerService, budgetMapper);
    }

    @Test
    void rejectsInvalidMonth() throws Exception {
        mvc.perform(get("/budget/20/2026-13")).andExpect(status().isBadRequest());
        verifyNoInteractions(ledgerService, budgetMapper);
    }
}
