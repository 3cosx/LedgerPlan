package cn.cosx.ledgerplan.business.transaction.service;

import cn.cosx.ledgerplan.business.idempotency.IdempotencyService;
import cn.cosx.ledgerplan.business.ledger.adapter.LedgerAdapter;
import cn.cosx.ledgerplan.business.transaction.domain.service.TransactionService;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionAndCategoryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionSingleLedgerQueryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.convert.TransactionBuilder;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionQueryRequest;
import cn.cosx.ledgerplan.business.transaction.dto.vo.TransactionLedgerPageVO;
import cn.cosx.ledgerplan.common.context.UserContext;
import cn.cosx.ledgerplan.common.context.UserContextHolder;
import cn.cosx.ledgerplan.common.exception.BizException;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
@ExtendWith(MockitoExtension.class)
class TransactionAggregateServiceTest {

    @Mock
    private TransactionService transactionService;
    @Mock
    private TransactionBuilder transactionBuilder;
    @Mock
    private TransactionWriteManager transactionWriteManager;
    @Mock
    private IdempotencyService idempotencyService;
    @Mock
    private LedgerAdapter ledgerAdapter;
    @Mock
    private Executor executor;

    private TransactionAggregateService service;

    @BeforeEach
    void setUp() {
        service = new TransactionAggregateService(transactionService, transactionBuilder,
                transactionWriteManager, idempotencyService, ledgerAdapter, executor);
        UserContextHolder.set(new UserContext(1L, "test@example.com", Set.of(), Set.of()));
    }

    @AfterEach
    void tearDown() {
        UserContextHolder.clear();
    }

    @Test
    void emptyQueriesLoadOnlyDefaultLedger() {
        when(ledgerAdapter.findDefaultLedgerId(1L)).thenReturn(10L);
        when(transactionService.listLedgerTransactions(any())).thenReturn(List.of());
        when(transactionBuilder.buildTransactionAndCategoryDTOList2TransactionDTO(any())).thenReturn(List.of());

        TransactionQueryRequest request = new TransactionQueryRequest();
        request.setTransactions(List.of());

        List<TransactionLedgerPageVO> result = service.listTransactionByLeger(request);

        assertEquals(1, result.size());
        ArgumentCaptor<TransactionSingleLedgerQueryDTO> captor =
                ArgumentCaptor.forClass(TransactionSingleLedgerQueryDTO.class);
        verify(transactionService).listLedgerTransactions(captor.capture());
        assertEquals(10L, captor.getValue().getLedgerId());
        assertEquals(1L, captor.getValue().getUserId());
        assertEquals(21, captor.getValue().getSize());
        verifyNoInteractions(executor);
    }

    @Test
    void emptyQueriesReturnEmptyWhenUserHasNoLedger() {
        when(ledgerAdapter.findDefaultLedgerId(1L)).thenReturn(null);

        TransactionQueryRequest request = new TransactionQueryRequest();
        request.setTransactions(List.of());

        assertTrue(service.listTransactionByLeger(request).isEmpty());
        verifyNoInteractions(transactionService, executor);
    }

    @Test
    void singleLedgerQuerySkipsExecutor() {
        when(transactionService.listLedgerTransactions(any())).thenReturn(List.of());
        when(transactionBuilder.buildTransactionAndCategoryDTOList2TransactionDTO(any())).thenReturn(List.of());

        TransactionQueryRequest.TransactionQuery query = new TransactionQueryRequest.TransactionQuery();
        query.setLedgerId(10L);
        TransactionQueryRequest request = new TransactionQueryRequest();
        request.setTransactions(List.of(query));

        List<TransactionLedgerPageVO> result = service.listTransactionByLeger(request);

        assertEquals(1, result.size());
        verifyNoInteractions(executor);
    }

    @Test
    void multipleLedgerQueriesKeepRequestOrder() {
        TransactionAggregateService directService = new TransactionAggregateService(transactionService,
                transactionBuilder, transactionWriteManager, idempotencyService, ledgerAdapter, Runnable::run);
        when(transactionService.listLedgerTransactions(any())).thenReturn(List.of());
        when(transactionBuilder.buildTransactionAndCategoryDTOList2TransactionDTO(any())).thenReturn(List.of());

        TransactionQueryRequest.TransactionQuery first = new TransactionQueryRequest.TransactionQuery();
        first.setLedgerId(10L);
        TransactionQueryRequest.TransactionQuery second = new TransactionQueryRequest.TransactionQuery();
        second.setLedgerId(20L);
        TransactionQueryRequest request = new TransactionQueryRequest();
        request.setTransactions(List.of(first, second));

        List<TransactionLedgerPageVO> result = directService.listTransactionByLeger(request);

        assertEquals(2, result.size());
        ArgumentCaptor<TransactionSingleLedgerQueryDTO> captor =
                ArgumentCaptor.forClass(TransactionSingleLedgerQueryDTO.class);
        verify(transactionService, times(2)).listLedgerTransactions(captor.capture());
        assertEquals(List.of(10L, 20L), captor.getAllValues().stream()
                .map(TransactionSingleLedgerQueryDTO::getLedgerId).toList());
        assertEquals(List.of(10L, 20L), result.stream()
                .map(TransactionLedgerPageVO::getLedgerId).toList());
    }

    @Test
    void hasMoreIsTrueWhenExtraRowExists() {
        TransactionQueryRequest.TransactionQuery query = new TransactionQueryRequest.TransactionQuery();
        query.setLedgerId(10L);
        query.setSize(1);
        TransactionQueryRequest request = new TransactionQueryRequest();
        request.setTransactions(List.of(query));

        when(transactionService.listLedgerTransactions(any()))
                .thenReturn(List.of(new TransactionAndCategoryDTO(), new TransactionAndCategoryDTO()));
        when(transactionBuilder.buildTransactionAndCategoryDTOList2TransactionDTO(any()))
                .thenReturn(List.of(new TransactionDTO()));

        List<TransactionLedgerPageVO> result = service.listTransactionByLeger(request);

        assertEquals(1, result.get(0).getItems().size());
        assertTrue(result.get(0).isHasMore());
        ArgumentCaptor<TransactionSingleLedgerQueryDTO> captor =
                ArgumentCaptor.forClass(TransactionSingleLedgerQueryDTO.class);
        verify(transactionService).listLedgerTransactions(captor.capture());
        assertEquals(2, captor.getValue().getSize());
    }

    @Test
    void rejectsReversedAmountRange() {
        TransactionQueryRequest.TransactionQuery query = new TransactionQueryRequest.TransactionQuery();
        query.setLedgerId(10L);
        query.setMinAmount(new BigDecimal("10"));
        query.setMaxAmount(new BigDecimal("5"));
        TransactionQueryRequest request = new TransactionQueryRequest();
        request.setTransactions(List.of(query));

        assertThrows(BizException.class, () -> service.listTransactionByLeger(request));
    }
}
