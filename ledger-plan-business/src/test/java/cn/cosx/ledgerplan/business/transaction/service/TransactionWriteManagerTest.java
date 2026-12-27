package cn.cosx.ledgerplan.business.transaction.service;

import cn.cosx.ledgerplan.business.account.service.AccountService;
import cn.cosx.ledgerplan.business.category.adapter.CategoryAdapter;
import cn.cosx.ledgerplan.business.idempotency.CreateReceipts;
import cn.cosx.ledgerplan.business.ledger.adapter.LedgerAdapter;
import cn.cosx.ledgerplan.business.plan.service.PlanTaskService;
import cn.cosx.ledgerplan.business.transaction.domain.TransactionDetails;
import cn.cosx.ledgerplan.business.transaction.persistence.TransactionRow;
import cn.cosx.ledgerplan.business.transaction.persistence.TransactionRepository;
import cn.cosx.ledgerplan.common.exception.BizException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.function.LongSupplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.lenient;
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
    private AccountService accountService;
    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private PlanTaskService planTaskService;
    @Mock
    private CreateReceipts receipts;
    @InjectMocks
    private TransactionWriteManager manager;

    @BeforeEach
    void firstSubmission() {
        lenient().when(receipts.execute(anyLong(), any(), any(), any(), any()))
                .thenAnswer(call -> call.getArgument(4, LongSupplier.class).getAsLong());
    }

    @Test
    void recordsBothTransferAccountsOnOneTransaction() {
        TransactionDetails transfer = transfer(30L);
        when(transactionRepository.save(any())).thenAnswer(call -> {
            TransactionRow row = call.getArgument(0);
            assertEquals(20L, row.getSourceAccountId());
            assertEquals(30L, row.getDestinationAccountId());
            assertEquals(new BigDecimal("10.00"), row.getAmount());
            assertNull(row.getCategoryId());
            row.setId(5L);
            return true;
        });

        assertEquals(5L, manager.create(1L, 10L, transfer, null, "transfer-01"));
        var order = inOrder(ledgerAdapter, accountService, transactionRepository);
        order.verify(ledgerAdapter).lockShared(1L, 10L);
        order.verify(accountService).requireActive(10L, 20L);
        order.verify(accountService).requireActive(10L, 30L);
        order.verify(transactionRepository).save(any());
        verifyNoInteractions(categoryAdapter);
    }

    @Test
    void verifiesTaskOwnershipBeforeWritingAnExpense() {
        TransactionDetails expense = new TransactionDetails(2, 40L, 20L, null,
                new BigDecimal("12.00"), null, null, null, null);
        when(transactionRepository.save(any())).thenAnswer(call -> {
            TransactionRow row = call.getArgument(0);
            assertEquals(18L, row.getPlanTaskId());
            row.setId(5L);
            return true;
        });

        assertEquals(5L, manager.create(1L, 10L, expense, 18L, "expense-01"));
        var order = inOrder(planTaskService, transactionRepository);
        order.verify(planTaskService).requireForExpense(1L, 18L);
        order.verify(transactionRepository).save(any());
    }

    @Test
    void rejectsNonExpensesOnCreationAndOnEditOfALinkedTransaction() {
        assertThrows(BizException.class, () -> manager.create(1L, 10L, transfer(30L), 18L, "transfer-02"));
        verifyNoInteractions(planTaskService, transactionRepository);

        var row = new TransactionRow();
        row.setLedgerId(10L);
        row.setPlanTaskId(18L);
        when(transactionRepository.getById(5L)).thenReturn(row);
        assertThrows(BizException.class, () -> manager.update(1L, 10L, 5L, transfer(30L)));
        verify(transactionRepository, never()).updateById(row);
    }

    @Test
    void rejectsSameAccountBeforePersisting() {
        TransactionDetails transfer = transfer(20L);

        assertThrows(BizException.class, () -> manager.create(1L, 10L, transfer, null, "transfer-01"));
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void updatesTransferToExpenseAndClearsDestination() {
        TransactionRow row = transferRow();
        when(transactionRepository.getById(5L)).thenReturn(row);
        when(transactionRepository.updateById(row)).thenReturn(true);
        TransactionDetails expense = new TransactionDetails(2, 40L, 20L, null,
                new BigDecimal("12.00"), null, null, null, null);

        manager.update(1L, 10L, 5L, expense);

        assertNull(row.getDestinationAccountId());
        assertEquals(40L, row.getCategoryId());
        assertEquals(new BigDecimal("12.00"), row.getAmount());
        verify(categoryAdapter).verifyForTransaction(10L, 40L, 2);
    }

    @Test
    void repeatedDeleteReturnsSuccessWithoutWriting() {
        TransactionRow row = transferRow();
        row.setIsDeleted(1);
        when(transactionRepository.getIncludingDeleted(1L, 5L)).thenReturn(row);

        manager.delete(1L, 5L);

        verify(transactionRepository, never()).removeById(anyLong());
        verifyNoInteractions(ledgerAdapter);
    }

    @Test
    void deletesBothSidesByLogicallyDeletingOneTransaction() {
        when(transactionRepository.getIncludingDeleted(1L, 5L)).thenReturn(transferRow());

        manager.delete(1L, 5L);

        var order = inOrder(ledgerAdapter, transactionRepository);
        order.verify(ledgerAdapter).lockWritable(1L, 10L);
        order.verify(transactionRepository).removeById(5L);
    }

    private TransactionDetails transfer(Long destinationAccountId) {
        return new TransactionDetails(3, null, 20L, destinationAccountId, new BigDecimal("10.00"),
                null, null, null, null);
    }

    private TransactionRow transferRow() {
        TransactionRow row = new TransactionRow();
        row.setId(5L);
        row.setLedgerId(10L);
        row.setType(3);
        row.setSourceAccountId(20L);
        row.setDestinationAccountId(30L);
        row.setAmount(new BigDecimal("10.00"));
        row.setIsDeleted(0);
        return row;
    }
}
