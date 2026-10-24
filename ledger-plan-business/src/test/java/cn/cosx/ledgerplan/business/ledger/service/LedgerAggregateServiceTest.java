package cn.cosx.ledgerplan.business.ledger.service;

import cn.cosx.ledgerplan.business.category.service.DefaultCategoryInitializer;
import cn.cosx.ledgerplan.business.idempotency.IdempotencyService;
import cn.cosx.ledgerplan.business.ledger.domain.entity.Ledger;
import cn.cosx.ledgerplan.business.ledger.domain.service.LedgerService;
import cn.cosx.ledgerplan.business.ledger.dto.convert.LedgerDtoConvertVo;
import cn.cosx.ledgerplan.business.ledger.dto.convert.LedgerRequestConvertEntity;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerStatisticsVO;
import cn.cosx.ledgerplan.business.transaction.domain.service.TransactionService;
import cn.cosx.ledgerplan.business.transaction.dto.CategoryStatisticsDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionStatisticsDTO;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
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
    private TransactionService transactionService;
    @Mock
    private IdempotencyService idempotencyService;
    @Mock
    private StringRedisTemplate redisTemplate;
    @Mock
    private TransactionTemplate transactionTemplate;

    private LedgerAggregateService service;

    @BeforeEach
    void setUp() {
        service = new LedgerAggregateService(ledgerService, ledgerDtoConvertVo, ledgerRequestConvertEntity,
                defaultCategoryInitializer, transactionService, idempotencyService, redisTemplate,
                transactionTemplate);
    }

    @Test
    void statisticsCombineLedgerTotalsAndMonthCategories() {
        Ledger ledger = new Ledger();
        ledger.setId(10L);
        ledger.setTotalInAmount(new BigDecimal("100.00"));
        ledger.setTotalOutAmount(new BigDecimal("40.00"));
        when(ledgerService.getRequiredLedger(1L, 10L)).thenReturn(ledger);

        TransactionStatisticsDTO statistics = new TransactionStatisticsDTO();
        statistics.setTransactionCount(3L);
        statistics.setTotalInAmount(new BigDecimal("100.00"));
        statistics.setTotalOutAmount(new BigDecimal("40.00"));
        statistics.setMonthInAmount(new BigDecimal("60.00"));
        statistics.setMonthOutAmount(new BigDecimal("30.00"));
        statistics.setLastTransactionTime(LocalDateTime.of(2026, 10, 20, 12, 0));
        when(transactionService.getStatistics(eq(10L), any())).thenReturn(statistics);

        CategoryStatisticsDTO food = categoryStatistics(2, 1L, "餐饮", "20.00");
        CategoryStatisticsDTO transport = categoryStatistics(2, 2L, "交通", "10.00");
        when(transactionService.listCategoryStatistics(eq(10L), any(), any()))
                .thenReturn(List.of(food, transport));

        LedgerStatisticsVO result = service.getLedgerStatistics(1L, 10L);

        assertEquals(new BigDecimal("60.00"), result.getBalance());
        assertEquals(new BigDecimal("30.00"), result.getMonthBalance());
        assertEquals(3L, result.getTransactionCount());
        assertEquals(2, result.getMonthCategories().size());
        assertEquals(new BigDecimal("66.67"), result.getMonthCategories().get(0).getPercentage());
        assertEquals(new BigDecimal("33.33"), result.getMonthCategories().get(1).getPercentage());
    }

    @Test
    void statisticsFallBackToZeroWhenMonthIsEmpty() {
        Ledger ledger = new Ledger();
        ledger.setId(10L);
        when(ledgerService.getRequiredLedger(1L, 10L)).thenReturn(ledger);
        when(transactionService.getStatistics(eq(10L), any())).thenReturn(new TransactionStatisticsDTO());
        when(transactionService.listCategoryStatistics(eq(10L), any(), any())).thenReturn(List.of());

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
