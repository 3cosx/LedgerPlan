package cn.cosx.ledgerplan.client.service;

import cn.cosx.ledgerplan.client.dto.LedgerRpcCreateRequest;
import cn.cosx.ledgerplan.client.dto.LedgerRpcDTO;
import cn.cosx.ledgerplan.client.dto.LedgerRpcDeleteResult;
import cn.cosx.ledgerplan.client.dto.LedgerRpcUpdateRequest;

import java.util.List;

/**
 * 账本 RPC 接口：所有方法都显式传入 userId，服务端不依赖 HTTP 上下文。
 */
public interface LedgerRpcService {

    List<LedgerRpcDTO> list(Long userId);

    List<LedgerRpcDTO> listArchived(Long userId);

    LedgerRpcDTO detail(Long userId, Long ledgerId);

    LedgerRpcDTO create(Long userId, LedgerRpcCreateRequest request, String idempotencyToken);

    LedgerRpcDTO update(Long userId, Long ledgerId, LedgerRpcUpdateRequest request);

    /**
     * 有流水的账本先归档；归档后再次删除才会逻辑删除。
     */
    LedgerRpcDeleteResult delete(Long userId, Long ledgerId);

    LedgerRpcDTO archive(Long userId, Long ledgerId);

    LedgerRpcDTO unarchive(Long userId, Long ledgerId);

    LedgerRpcDTO setDefault(Long userId, Long ledgerId);
}
