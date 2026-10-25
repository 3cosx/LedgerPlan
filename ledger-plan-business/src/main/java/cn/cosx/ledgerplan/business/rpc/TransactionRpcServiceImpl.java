package cn.cosx.ledgerplan.business.rpc;

import cn.cosx.ledgerplan.business.idempotency.IdempotencyToken;
import cn.cosx.ledgerplan.business.idempotency.IdempotencyUser;
import cn.cosx.ledgerplan.business.idempotency.Idempotent;
import cn.cosx.ledgerplan.business.rpc.convert.RpcConvertor;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionQueryRequest;
import cn.cosx.ledgerplan.business.transaction.dto.vo.TransactionLedgerPageVO;
import cn.cosx.ledgerplan.business.transaction.dto.vo.TransactionResponse;
import cn.cosx.ledgerplan.business.transaction.service.TransactionAggregateService;
import cn.cosx.ledgerplan.client.dto.TransactionRpcCreateRequest;
import cn.cosx.ledgerplan.client.dto.TransactionRpcDTO;
import cn.cosx.ledgerplan.client.dto.TransactionRpcQuery;
import cn.cosx.ledgerplan.client.dto.TransactionRpcUpdateRequest;
import cn.cosx.ledgerplan.client.service.TransactionRpcService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;

import java.util.List;

@DubboService
@RequiredArgsConstructor
public class TransactionRpcServiceImpl implements TransactionRpcService {

    private final TransactionAggregateService transactionAggregateService;

    private final RpcConvertor rpcConvertor;

    @Override
    public List<TransactionRpcDTO> listByLedger(Long userId, TransactionRpcQuery query) {
        TransactionQueryRequest request = query == null || query.getLedgerId() == null
                ? new TransactionQueryRequest()
                : rpcConvertor.toQueryRequest(query);
        List<TransactionLedgerPageVO> result = transactionAggregateService.listTransactionByLeger(userId, request);
        if (result.isEmpty()) {
            return List.of();
        }
        return rpcConvertor.toTransactionRpcList(result.get(0).getItems());
    }

    @Override
    public TransactionRpcDTO detail(Long userId, Long transactionId) {
        return rpcConvertor.toRpc(transactionAggregateService.getTransaction(userId, transactionId));
    }

    @Override
    @Idempotent
    public Long create(@IdempotencyUser Long userId, TransactionRpcCreateRequest request,
                       @IdempotencyToken String idempotencyToken) {
        TransactionResponse response = transactionAggregateService.createTransaction(userId,
                rpcConvertor.toRequest(request));
        return response.getTransactionId();
    }

    @Override
    public void update(Long userId, TransactionRpcUpdateRequest request) {
        transactionAggregateService.updateTransaction(userId, rpcConvertor.toRequest(request));
    }

    @Override
    public void delete(Long userId, Long transactionId) {
        transactionAggregateService.deleteTransaction(userId, transactionId);
    }
}
