package cn.cosx.ledgerplan.business.rpc;

import cn.cosx.ledgerplan.business.bookkeeping.service.LedgerAggregateService;
import cn.cosx.ledgerplan.business.rpc.convert.RpcConvertor;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionSingleLedgerQueryDTO;
import cn.cosx.ledgerplan.business.transaction.service.TransactionQueryService;
import cn.cosx.ledgerplan.business.transaction.service.TransactionWriteManager;
import cn.cosx.ledgerplan.client.dto.TransactionRpcCreateRequest;
import cn.cosx.ledgerplan.client.dto.TransactionRpcDTO;
import cn.cosx.ledgerplan.client.dto.TransactionRpcPage;
import cn.cosx.ledgerplan.client.dto.TransactionRpcQuery;
import cn.cosx.ledgerplan.client.dto.TransactionRpcUpdateRequest;
import cn.cosx.ledgerplan.client.service.TransactionRpcService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;

import java.util.List;

@DubboService(retries = 0)
@RequiredArgsConstructor
public class TransactionRpcServiceImpl implements TransactionRpcService {

    private final LedgerAggregateService ledgerAggregateService;
    private final TransactionQueryService transactionQueryService;
    private final TransactionWriteManager transactionWriteManager;

    private final RpcConvertor rpcConvertor;

    @Override
    public TransactionRpcPage pageByLedger(Long userId, TransactionRpcQuery query) {
        var criteria = query == null ? new TransactionSingleLedgerQueryDTO() : rpcConvertor.toQuery(query);
        var page = ledgerAggregateService.listTransactions(userId, criteria);
        return new TransactionRpcPage(page.getLedgerId(), rpcConvertor.toTransactionRpcList(page.getItems()),
                page.isHasMore());
    }

    @Override
    public List<TransactionRpcDTO> listByLedger(Long userId, TransactionRpcQuery query) {
        return pageByLedger(userId, query).getItems();
    }

    @Override
    public TransactionRpcDTO detail(Long userId, Long transactionId) {
        return rpcConvertor.toRpc(transactionQueryService.getTransaction(userId, transactionId));
    }

    @Override
    public Long create(Long userId, TransactionRpcCreateRequest request,
                       String requestId) {
        return transactionWriteManager.create(userId, request.getLedgerId(), rpcConvertor.toDetails(request),
                request.getPlanTaskId(), requestId);
    }

    @Override
    public void update(Long userId, TransactionRpcUpdateRequest request) {
        transactionWriteManager.update(userId, request.getLedgerId(), request.getTransactionId(),
                rpcConvertor.toDetails(request));
    }

    @Override
    public void delete(Long userId, Long transactionId) {
        transactionWriteManager.delete(userId, transactionId);
    }
}
