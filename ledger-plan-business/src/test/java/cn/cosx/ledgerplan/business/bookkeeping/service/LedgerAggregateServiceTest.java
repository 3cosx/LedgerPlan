package cn.cosx.ledgerplan.business.bookkeeping.service;

import cn.cosx.ledgerplan.business.category.service.DefaultCategoryInitializer;
import cn.cosx.ledgerplan.business.ledger.domain.entity.Ledger;
import cn.cosx.ledgerplan.business.ledger.domain.service.LedgerService;
import cn.cosx.ledgerplan.business.ledger.dto.LedgerDTO;
import cn.cosx.ledgerplan.business.ledger.dto.convert.LedgerDtoConvertVo;
import cn.cosx.ledgerplan.business.ledger.dto.convert.LedgerRequestConvertEntity;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerStatisticsVO;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerVO;
import cn.cosx.ledgerplan.business.transaction.service.TransactionQueryService;
import cn.cosx.ledgerplan.business.transaction.dto.CategoryStatisticsDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionStatisticsDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.transaction.support.TransactionCallback;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class LedgerAggregateServiceTest {

    @Mock
    private LedgerService ledgerService;
    @Mock
    private LedgerDtoConvertVo ledgerDtoConvertVo;
    @Mock
    private LedgerRequestConvertEntity ledgerRequestConvertEntity;
    @Mock
    private DefaultCategoryInitializer defaultCategoryInitializer;
    @Mock
    private TransactionQueryService transactionQueryService;
    @Mock
    private TransactionTemplate transactionTemplate;

    private LedgerAggregateService service;

    @BeforeEach
    void setUp() {
        service = new LedgerAggregateService(ledgerService, ledgerDtoConvertVo, ledgerRequestConvertEntity,
                defaultCategoryInitializer, transactionQueryService, transactionTemplate);
    }

    @Test
    void firstAccessCreatesLedgerAndInitializesCategories() {
        LedgerDTO created = new LedgerDTO();
        created.setId(10L);
        LedgerVO response = new LedgerVO();
        response.setId(10L);
        when(transactionTemplate.execute(any())).thenAnswer(call ->
                call.<TransactionCallback<LedgerVO>>getArgument(0).doInTransaction(null));
        when(ledgerService.createLedger(eq(1L), any(Ledger.class))).thenAnswer(call -> {
            assertEquals("我的账本", call.<Ledger>getArgument(1).getLedgerName());
            return created;
        });
        when(ledgerDtoConvertVo.toVo(created)).thenReturn(response);

        assertEquals(10L, service.getOrCreateLedger(1L).getId());
        verify(defaultCategoryInitializer).initialize(1L, 10L);
    }

    @Test
    void returnsExistingLedgerWithoutOpeningWriteTransaction() {
        LedgerDTO existing = new LedgerDTO();
        LedgerVO response = new LedgerVO();
        when(ledgerService.findLedger(1L)).thenReturn(existing);
        when(ledgerDtoConvertVo.toVo(existing)).thenReturn(response);

        assertEquals(response, service.getOrCreateLedger(1L));
        verifyNoInteractions(transactionTemplate, defaultCategoryInitializer);
    }

    @Test
    void concurrentInitializationReturnsCommittedLedger() {
        LedgerDTO concurrentLedger = new LedgerDTO();
        LedgerVO response = new LedgerVO();
        response.setId(10L);
        when(ledgerService.findLedger(1L)).thenReturn(null, concurrentLedger);
        when(transactionTemplate.execute(any())).thenThrow(new DuplicateKeyException("uk_ledger_user"));
        when(ledgerDtoConvertVo.toVo(concurrentLedger)).thenReturn(response);

        assertEquals(10L, service.getOrCreateLedger(1L).getId());
        verifyNoInteractions(defaultCategoryInitializer);
    }

    @Test
    void statisticsCombineLedgerTotalsAndMonthCategories() {
        TransactionStatisticsDTO statistics = new TransactionStatisticsDTO();
        statistics.setTransactionCount(3L);
        statistics.setTotalInAmount(new BigDecimal("100.00"));
        statistics.setTotalOutAmount(new BigDecimal("40.00"));
        statistics.setMonthInAmount(new BigDecimal("60.00"));
        statistics.setMonthOutAmount(new BigDecimal("30.00"));
        statistics.setLastTransactionTime(LocalDateTime.of(2026, 10, 20, 12, 0));


        CategoryStatisticsDTO food = categoryStatistics(2, 1L, "餐饮", "20.00");
        CategoryStatisticsDTO transport = categoryStatistics(2, 2L, "交通", "10.00");
        when(transactionQueryService.getLedgerActivity(eq(1L), eq(10L), any(), any()))
                .thenReturn(new TransactionQueryService.LedgerActivity(statistics, List.of(food, transport)));

        LedgerStatisticsVO result = service.getLedgerStatistics(1L, 10L);

        assertEquals(new BigDecimal("60.00"), result.getBalance());
        assertEquals(new BigDecimal("30.00"), result.getMonthBalance());
        assertEquals(3L, result.getTransactionCount());
        assertEquals(2, result.getMonthCategories().size());
        assertEquals(new BigDecimal("66.67"), result.getMonthCategories().get(0).getPercentage());
        assertEquals(new BigDecimal("33.33"), result.getMonthCategories().get(1).getPercentage());
    }

    @Test
    void statisticsReturnZeroWhenMonthIsEmpty() {
        TransactionStatisticsDTO statistics = new TransactionStatisticsDTO();
        statistics.setTransactionCount(0L);
        statistics.setTotalInAmount(BigDecimal.ZERO);
        statistics.setTotalOutAmount(BigDecimal.ZERO);
        statistics.setMonthInAmount(BigDecimal.ZERO);
        statistics.setMonthOutAmount(BigDecimal.ZERO);

        when(transactionQueryService.getLedgerActivity(eq(1L), eq(10L), any(), any()))
                .thenReturn(new TransactionQueryService.LedgerActivity(statistics, List.of()));

        LedgerStatisticsVO result = service.getLedgerStatistics(1L, 10L);

        assertEquals(BigDecimal.ZERO, result.getBalance());
        assertEquals(0L, result.getTransactionCount());
        assertEquals(List.of(), result.getMonthCategories());
    }

    private CategoryStatisticsDTO categoryStatistics(Integer type, Long categoryId, String name, String amount) {
        CategoryStatisticsDTO dto = new CategoryStatisticsDTO();
        dto.setType(type);
        dto.setCategoryId(categoryId);
        dto.setCategoryName(name);
        dto.setAmount(new BigDecimal(amount));
        return dto;
    }
}
