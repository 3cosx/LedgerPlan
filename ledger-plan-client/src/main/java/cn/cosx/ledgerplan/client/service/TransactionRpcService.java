package cn.cosx.ledgerplan.client.service;

import cn.cosx.ledgerplan.client.dto.TransactionRpcCreateRequest;
import cn.cosx.ledgerplan.client.dto.TransactionRpcDTO;
import cn.cosx.ledgerplan.client.dto.TransactionRpcPage;
import cn.cosx.ledgerplan.client.dto.TransactionRpcQuery;
import cn.cosx.ledgerplan.client.dto.TransactionRpcUpdateRequest;

import java.util.List;

/**
 * 交易 RPC 接口：所有方法都显式传入 userId，服务端不依赖 HTTP 上下文。
 */
public interface TransactionRpcService {

    TransactionRpcPage pageByLedger(Long userId, TransactionRpcQuery query);

    List<TransactionRpcDTO> listByLedger(Long userId, TransactionRpcQuery query);

    TransactionRpcDTO detail(Long userId, Long transactionId);

    Long create(Long userId, TransactionRpcCreateRequest request, String requestId);

    void update(Long userId, TransactionRpcUpdateRequest request);

    void delete(Long userId, Long transactionId);
}
