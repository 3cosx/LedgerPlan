package cn.cosx.ledgerplan.business.rpc;

import cn.cosx.ledgerplan.business.idempotency.IdempotencyToken;
import cn.cosx.ledgerplan.business.idempotency.IdempotencyUser;
import cn.cosx.ledgerplan.business.idempotency.Idempotent;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerDeleteResultVO;
import cn.cosx.ledgerplan.business.ledger.service.LedgerAggregateService;
import cn.cosx.ledgerplan.business.rpc.convert.RpcConvertor;
import cn.cosx.ledgerplan.client.dto.LedgerRpcCreateRequest;
import cn.cosx.ledgerplan.client.dto.LedgerRpcDTO;
import cn.cosx.ledgerplan.client.dto.LedgerRpcDeleteResult;
import cn.cosx.ledgerplan.client.dto.LedgerRpcUpdateRequest;
import cn.cosx.ledgerplan.client.service.LedgerRpcService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;

import java.util.List;

@DubboService
@RequiredArgsConstructor
public class LedgerRpcServiceImpl implements LedgerRpcService {

    private final LedgerAggregateService ledgerAggregateService;

    private final RpcConvertor rpcConvertor;

    @Override
    public List<LedgerRpcDTO> list(Long userId) {
        return ledgerAggregateService.getLedgerList(userId).getLedgers().stream()
                .map(rpcConvertor::toRpc)
                .toList();
    }

    @Override
    public List<LedgerRpcDTO> listArchived(Long userId) {
        return ledgerAggregateService.getLedgerList(userId, true).getLedgers().stream()
                .filter(ledger -> ledger.getIsArchived() != null && ledger.getIsArchived() == 1)
                .map(rpcConvertor::toRpc)
                .toList();
    }

    @Override
    public LedgerRpcDTO detail(Long userId, Long ledgerId) {
        return rpcConvertor.toRpc(ledgerAggregateService.getLedger(userId, ledgerId));
    }

    @Override
    @Idempotent
    public LedgerRpcDTO create(@IdempotencyUser Long userId, LedgerRpcCreateRequest request,
                               @IdempotencyToken String idempotencyToken) {
        return rpcConvertor.toRpc(ledgerAggregateService.createLedger(userId, rpcConvertor.toRequest(request)));
    }

    @Override
    public LedgerRpcDTO update(Long userId, Long ledgerId, LedgerRpcUpdateRequest request) {
        return rpcConvertor.toRpc(ledgerAggregateService.updateLedger(userId, ledgerId,
                rpcConvertor.toRequest(request)));
    }

    @Override
    public LedgerRpcDeleteResult delete(Long userId, Long ledgerId) {
        LedgerDeleteResultVO result = ledgerAggregateService.deleteLedger(userId, ledgerId);
        LedgerRpcDeleteResult rpc = new LedgerRpcDeleteResult();
        rpc.setLedgerId(result.getLedgerId());
        rpc.setDeleted(result.isDeleted());
        rpc.setArchived(result.isArchived());
        return rpc;
    }

    @Override
    public LedgerRpcDTO archive(Long userId, Long ledgerId) {
        return rpcConvertor.toRpc(ledgerAggregateService.archiveLedger(userId, ledgerId));
    }

    @Override
    public LedgerRpcDTO unarchive(Long userId, Long ledgerId) {
        return rpcConvertor.toRpc(ledgerAggregateService.unarchiveLedger(userId, ledgerId));
    }

    @Override
    public LedgerRpcDTO setDefault(Long userId, Long ledgerId) {
        return rpcConvertor.toRpc(ledgerAggregateService.setDefaultLedger(userId, ledgerId));
    }
}
