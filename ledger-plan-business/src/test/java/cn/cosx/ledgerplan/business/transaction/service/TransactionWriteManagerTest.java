package cn.cosx.ledgerplan.business.transaction.service;

import cn.cosx.ledgerplan.business.category.adapter.CategoryAdapter;
import cn.cosx.ledgerplan.business.ledger.adapter.LedgerAdapter;
import cn.cosx.ledgerplan.business.transaction.domain.entity.Transaction;
import cn.cosx.ledgerplan.business.transaction.domain.service.TransactionService;
import cn.cosx.ledgerplan.common.exception.BizException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InOrder;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionWriteManagerTest {

    @Mock
    private LedgerAdapter ledgerAdapter;
    @Mock
    private CategoryAdapter categoryAdapter;
    @Mock
    private TransactionService transactionService;
    @Mock
    private TransactionTemplate transactionTemplate;

    private TransactionWriteManager manager;

    @BeforeEach
    void setUp() {
        manager = new TransactionWriteManager(ledgerAdapter, categoryAdapter, transactionService, transactionTemplate);
        doAnswer(invocation -> {
            Consumer<?> action = invocation.getArgument(0);
            action.accept(null);
            return null;
        }).when(transactionTemplate).executeWithoutResult(any());
    }

    @Test
    void repeatedDeleteReturnsSuccessWithoutAdjustingLedger() {
        when(transactionService.getIncludingDeleted(1L, 5L)).thenReturn(deletedTransaction());

        manager.delete(1L, 5L);

        verify(transactionService, never()).removeById(anyLong());
        verifyNoInteractions(ledgerAdapter);
    }

    @Test
    void deleteRemovesRowBeforeReversingLedgerAmount() {
        when(transactionService.getIncludingDeleted(1L, 5L)).thenReturn(activeTransaction());
        when(transactionService.removeById(5L)).thenReturn(true);

        manager.delete(1L, 5L);

        InOrder inOrder = inOrder(transactionService, ledgerAdapter);
        inOrder.verify(transactionService).removeById(5L);
        inOrder.verify(ledgerAdapter).adjustAmount(1L, 10L, 2, new BigDecimal("-10.00"));
    }

    @Test
    void concurrentDeleteReturnsSuccessWithoutDoubleReversal() {
        when(transactionService.getIncludingDeleted(1L, 5L)).thenReturn(activeTransaction());
        when(transactionService.removeById(5L)).thenReturn(false);

        manager.delete(1L, 5L);

        verify(ledgerAdapter).verifyWritable(1L, 10L);
        verify(ledgerAdapter, never()).adjustAmount(anyLong(), anyLong(), anyInt(), any());
    }

    @Test
    void unknownTransactionReturnsNotFound() {
        when(transactionService.getIncludingDeleted(1L, 5L)).thenReturn(null);

        assertThrows(BizException.class, () -> manager.delete(1L, 5L));
        verifyNoInteractions(ledgerAdapter);
    }

    private Transaction activeTransaction() {
        Transaction transaction = new Transaction();
        transaction.setId(5L);
        transaction.setLedgerId(10L);
        transaction.setType(2);
        transaction.setAmount(new BigDecimal("10.00"));
        transaction.setIsDeleted(0);
        return transaction;
    }

    private Transaction deletedTransaction() {
        Transaction transaction = activeTransaction();
        transaction.setIsDeleted(1);
        return transaction;
    }
}
