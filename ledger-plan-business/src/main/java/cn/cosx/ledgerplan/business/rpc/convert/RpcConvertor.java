package cn.cosx.ledgerplan.business.rpc.convert;

import cn.cosx.ledgerplan.business.category.dto.request.CategoryCreateRequest;
import cn.cosx.ledgerplan.business.category.dto.request.CategoryUpdateRequest;
import cn.cosx.ledgerplan.business.category.dto.vo.CategoryVO;
import cn.cosx.ledgerplan.business.ledger.dto.request.LedgerCreateRequest;
import cn.cosx.ledgerplan.business.ledger.dto.request.LedgerUpdateRequest;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerVO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionDTO;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionCreateRequest;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionQueryRequest;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionUpdateRequest;
import cn.cosx.ledgerplan.client.dto.CategoryRpcCreateRequest;
import cn.cosx.ledgerplan.client.dto.CategoryRpcDTO;
import cn.cosx.ledgerplan.client.dto.CategoryRpcUpdateRequest;
import cn.cosx.ledgerplan.client.dto.LedgerRpcCreateRequest;
import cn.cosx.ledgerplan.client.dto.LedgerRpcDTO;
import cn.cosx.ledgerplan.client.dto.LedgerRpcUpdateRequest;
import cn.cosx.ledgerplan.client.dto.TransactionRpcCreateRequest;
import cn.cosx.ledgerplan.client.dto.TransactionRpcDTO;
import cn.cosx.ledgerplan.client.dto.TransactionRpcQuery;
import cn.cosx.ledgerplan.client.dto.TransactionRpcUpdateRequest;
import cn.cosx.ledgerplan.common.pair.IntegerStringPair;
import cn.cosx.ledgerplan.common.pair.LongStringPair;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * RPC 契约与业务内部模型之间的转换。
 */
@Component
public class RpcConvertor {

    public LedgerRpcDTO toRpc(LedgerVO vo) {
        if (vo == null) {
            return null;
        }
        LedgerRpcDTO rpc = new LedgerRpcDTO();
        rpc.setId(vo.getId());
        rpc.setLedgerName(vo.getLedgerName());
        rpc.setIcon(vo.getIcon());
        rpc.setDescription(vo.getDescription());
        rpc.setCurrency(vo.getCurrency());
        rpc.setTotalInAmount(vo.getTotalInAmount());
        rpc.setTotalOutAmount(vo.getTotalOutAmount());
        rpc.setIsDefault(vo.getIsDefault());
        rpc.setIsArchived(vo.getIsArchived());
        rpc.setArchivedAt(vo.getArchivedAt());
        rpc.setCreatedAt(vo.getCreatedAt());
        rpc.setUpdatedAt(vo.getUpdatedAt());
        return rpc;
    }

    public CategoryRpcDTO toRpc(CategoryVO vo) {
        if (vo == null) {
            return null;
        }
        CategoryRpcDTO rpc = new CategoryRpcDTO();
        rpc.setId(vo.getId());
        rpc.setLedgerId(vo.getLedgerId());
        rpc.setParentId(vo.getParentId());
        rpc.setCategoryName(vo.getCategoryName());
        rpc.setIcon(vo.getIcon());
        rpc.setType(vo.getType());
        rpc.setIsSystem(vo.getIsSystem());
        rpc.setSort(vo.getSort());
        if (vo.getChildren() != null) {
            rpc.setChildren(vo.getChildren().stream().map(this::toRpc).toList());
        }
        return rpc;
    }

    public TransactionRpcDTO toRpc(TransactionDTO dto) {
        if (dto == null) {
            return null;
        }
        TransactionRpcDTO rpc = new TransactionRpcDTO();
        rpc.setId(dto.getId());
        LongStringPair ledgerPair = dto.getLedgerPair();
        if (ledgerPair != null) {
            rpc.setLedgerId(ledgerPair.getKey());
            rpc.setLedgerName(ledgerPair.getValue());
        }
        LongStringPair categoryPair = dto.getCategoryPair();
        if (categoryPair != null) {
            rpc.setCategoryId(categoryPair.getKey());
            rpc.setCategoryName(categoryPair.getValue());
        }
        IntegerStringPair payChannel = dto.getPayChannel();
        if (payChannel != null) {
            rpc.setPayChannel(payChannel.getKey());
            rpc.setPayChannelDesc(payChannel.getValue());
        }
        IntegerStringPair transactionType = dto.getTransactionType();
        if (transactionType != null) {
            rpc.setType(transactionType.getKey());
            rpc.setTypeDesc(transactionType.getValue());
        }
        rpc.setAmount(dto.getAmount());
        rpc.setTransactionTime(dto.getTransactionTime());
        rpc.setRemark(dto.getRemark());
        rpc.setTags(dto.getTags());
        rpc.setAttachUrl(dto.getAttachUrl());
        return rpc;
    }

    public List<TransactionRpcDTO> toTransactionRpcList(List<TransactionDTO> dtos) {
        return dtos.stream().map(this::toRpc).toList();
    }

    public LedgerCreateRequest toRequest(LedgerRpcCreateRequest request) {
        LedgerCreateRequest target = new LedgerCreateRequest();
        target.setLedgerName(request.getLedgerName());
        target.setIcon(request.getIcon());
        target.setDescription(request.getDescription());
        target.setCurrency(request.getCurrency());
        return target;
    }

    public LedgerUpdateRequest toRequest(LedgerRpcUpdateRequest request) {
        LedgerUpdateRequest target = new LedgerUpdateRequest();
        target.setLedgerName(request.getLedgerName());
        target.setIcon(request.getIcon());
        target.setDescription(request.getDescription());
        target.setCurrency(request.getCurrency());
        return target;
    }

    public CategoryCreateRequest toRequest(CategoryRpcCreateRequest request) {
        CategoryCreateRequest target = new CategoryCreateRequest();
        target.setLedgerId(request.getLedgerId());
        target.setParentId(request.getParentId());
        target.setCategoryName(request.getCategoryName());
        target.setIcon(request.getIcon());
        target.setType(request.getType());
        target.setSort(request.getSort());
        return target;
    }

    public CategoryUpdateRequest toRequest(CategoryRpcUpdateRequest request) {
        CategoryUpdateRequest target = new CategoryUpdateRequest();
        target.setCategoryName(request.getCategoryName());
        target.setIcon(request.getIcon());
        target.setSort(request.getSort());
        return target;
    }

    public TransactionCreateRequest toRequest(TransactionRpcCreateRequest request) {
        TransactionCreateRequest.TransactionCreate transaction = new TransactionCreateRequest.TransactionCreate();
        transaction.setLedgerId(request.getLedgerId());
        transaction.setType(request.getType());
        transaction.setCategoryId(request.getCategoryId());
        transaction.setPayChannel(request.getPayChannel());
        transaction.setAmount(request.getAmount());
        transaction.setTransactionTime(request.getTransactionTime());
        transaction.setTags(request.getTags());
        transaction.setAttach_url(request.getAttachUrl());
        transaction.setRemark(request.getRemark());
        TransactionCreateRequest target = new TransactionCreateRequest();
        target.setTransaction(transaction);
        return target;
    }

    public TransactionUpdateRequest toRequest(TransactionRpcUpdateRequest request) {
        TransactionUpdateRequest.TransactionUpdate transaction = new TransactionUpdateRequest.TransactionUpdate();
        transaction.setTransactionId(request.getTransactionId());
        transaction.setLedgerId(request.getLedgerId());
        transaction.setType(request.getType());
        transaction.setCategoryId(request.getCategoryId());
        transaction.setPayChannel(request.getPayChannel());
        transaction.setAmount(request.getAmount());
        transaction.setTransactionTime(request.getTransactionTime());
        transaction.setTags(request.getTags());
        transaction.setAttach_url(request.getAttachUrl());
        transaction.setRemark(request.getRemark());
        TransactionUpdateRequest target = new TransactionUpdateRequest();
        target.setTransaction(transaction);
        return target;
    }

    public TransactionQueryRequest toQueryRequest(TransactionRpcQuery query) {
        TransactionQueryRequest.TransactionQuery transactionQuery = new TransactionQueryRequest.TransactionQuery();
        transactionQuery.setLedgerId(query.getLedgerId());
        transactionQuery.setType(query.getType());
        transactionQuery.setCategoryId(query.getCategoryId());
        transactionQuery.setPayChannel(query.getPayChannel());
        transactionQuery.setKeyword(query.getKeyword());
        transactionQuery.setMinAmount(query.getMinAmount());
        transactionQuery.setMaxAmount(query.getMaxAmount());
        transactionQuery.setTags(query.getTags());
        transactionQuery.setStartTime(query.getStartTime());
        transactionQuery.setEndTime(query.getEndTime());
        transactionQuery.setLastTransactionTime(query.getLastTransactionTime());
        transactionQuery.setLastTransactionId(query.getLastTransactionId());
        transactionQuery.setSize(query.getSize());
        TransactionQueryRequest target = new TransactionQueryRequest();
        target.setTransactions(List.of(transactionQuery));
        return target;
    }
}
