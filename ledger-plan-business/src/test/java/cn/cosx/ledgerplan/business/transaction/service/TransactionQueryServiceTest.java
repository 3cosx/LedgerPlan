package cn.cosx.ledgerplan.business.transaction.service;

import cn.cosx.ledgerplan.business.ledger.adapter.LedgerAdapter;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionAndCategoryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionSingleLedgerQueryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.convert.TransactionBuilder;
import cn.cosx.ledgerplan.business.transaction.persistence.TransactionRepository;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class TransactionQueryServiceTest {
    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private TransactionBuilder transactionBuilder;
    @Mock
    private LedgerAdapter ledgerAdapter;
    @InjectMocks
    private TransactionQueryService service;

    @Test
    void usesUserLedgerAndReadsExtraRowForPagination() {
        var query = ledgerQuery();
        query.setSize(1);
        when(transactionRepository.listLedgerTransactions(query))
                .thenReturn(List.of(new TransactionAndCategoryDTO(), new TransactionAndCategoryDTO()));
        when(transactionBuilder.buildTransactionAndCategoryDTOList2TransactionDTO(any()))
                .thenReturn(List.of(new TransactionDTO()));

        var result = service.listByLedger(1L, query);

        verify(ledgerAdapter).verifyOwner(1L, 10L);
        assertEquals(10L, result.getLedgerId());
        assertEquals(1L, query.getUserId());
        assertEquals(2, query.getSize());
        assertEquals(1, result.getItems().size());
        assertTrue(result.isHasMore());
    }

    @Test
    void rejectsForeignLedgerBeforeReadingTransactions() {
        doThrow(new BizException(CommonErrorCode.NOT_FOUND, "账本不存在"))
                .when(ledgerAdapter).verifyOwner(1L, 10L);

        assertThrows(BizException.class, () -> service.listByLedger(1L, ledgerQuery()));
        verifyNoInteractions(transactionRepository);
    }

    @Test
    void rejectsReversedAmountRange() {
        var query = ledgerQuery();
        query.setMinAmount(new BigDecimal("10"));
        query.setMaxAmount(new BigDecimal("5"));

        assertThrows(BizException.class, () -> service.listByLedger(1L, query));
        verifyNoInteractions(transactionRepository);
    }

    private TransactionSingleLedgerQueryDTO ledgerQuery() {
        var query = new TransactionSingleLedgerQueryDTO();
        query.setLedgerId(10L);
        return query;
    }
}
