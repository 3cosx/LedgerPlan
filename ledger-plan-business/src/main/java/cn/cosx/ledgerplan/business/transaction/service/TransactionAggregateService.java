package cn.cosx.ledgerplan.business.transaction.service;

import cn.cosx.ledgerplan.business.transaction.domain.service.TransactionService;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionCreateDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionSingleLedgerQueryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionUpdateDTO;
import cn.cosx.ledgerplan.business.transaction.dto.convert.TransactionBuilder;
import cn.cosx.ledgerplan.business.transaction.dto.convert.TransactionConvertor;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionCreateRequest;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionQueryRequest;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionUpdateRequest;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executor;
import java.util.stream.Collectors;

/**
 * 交易的读写用例：按账本批量查流水、记一笔流水。
 */
@Service
@RequiredArgsConstructor
public class TransactionAggregateService {

    private final TransactionService transactionService;

    private final TransactionBuilder transactionBuilder;

    private final TransactionWriteManager transactionWriteManager;

    private final Executor ledgerPlanTaskExecutor;

    public List<List<TransactionDTO>> listTransactionByLeger(TransactionQueryRequest request) {
        List<TransactionQueryRequest.TransactionQuery> queries = request.getTransactions();
        if (CollectionUtils.isEmpty(queries)) {
            throw new RuntimeException("请选择账本");
        }
        return queries.stream()
                .map(query -> CompletableFuture.supplyAsync(() -> listByLedger(query), ledgerPlanTaskExecutor))
                .map(CompletableFuture::join)
                .collect(Collectors.toList());
    }

    public void createTransaction(TransactionCreateRequest request) {
        TransactionCreateDTO transactionCreateDTO = TransactionConvertor.INSTANCE.transactionCreate2Dto(request);
        transactionWriteManager.create(transactionCreateDTO);
    }

    public void updateTransaction(TransactionUpdateRequest request) {
        TransactionUpdateDTO transactionUpdateDTO = TransactionConvertor.INSTANCE.transactionUpdate2Dto(request);
        transactionWriteManager.update(transactionUpdateDTO);
    }

    private List<TransactionDTO> listByLedger(TransactionQueryRequest.TransactionQuery query) {
        TransactionSingleLedgerQueryDTO queryDTO = TransactionConvertor.INSTANCE.transactionQuery2Dto(query);
        return transactionBuilder.buildTransactionAndCategoryDTOList2TransactionDTO(
                transactionService.listLedgerTransactions(queryDTO));
    }
}
