package cn.cosx.ledgerplan.business.ledger.adapter;

import cn.cosx.ledgerplan.business.ledger.domain.service.LedgerService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 为其它业务提供账本归属和读写状态校验。
 */
@Component
@RequiredArgsConstructor
public class LedgerAdapter {

    private final LedgerService ledgerService;

    /**
     * 校验账本是否属于该用户，不属于时按「账本不存在」拒绝。
     */
    public void verifyOwner(Long userId, Long ledgerId) {
        ledgerService.getRequiredLedger(userId, ledgerId);
    }

    /**
     * 在调用方的写事务内锁定用户账本，串行化业务写入。
     */
    public void lockWritable(Long userId, Long ledgerId) {
        ledgerService.getRequiredLedgerForUpdate(userId, ledgerId);
    }

    /** 在写事务内持有共享账本锁，允许其它共享持锁者并行。 */
    public void lockShared(Long userId, Long ledgerId) {
        ledgerService.getRequiredLedgerForShare(userId, ledgerId);
    }
}
