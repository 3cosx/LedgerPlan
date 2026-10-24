package cn.cosx.ledgerplan.business.ledger.adapter;

import cn.cosx.ledgerplan.business.ledger.domain.entity.Ledger;
import cn.cosx.ledgerplan.business.ledger.domain.service.LedgerService;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;

/**
 * 账本对其它功能的适配层：把交易侧的写入翻译成账本金额的累加。
 */
@Component
@RequiredArgsConstructor
public class LedgerAdapter {

    private final LedgerService ledgerService;

    /**
     * 按交易类型累加账本金额：1 为转入，2 为支出。
     *
     * @param userId  账本归属人，同时校验账本是否属于该用户
     * @param ledgerId 账本主键
     * @param type     1 转入，2 支出
     * @param amount   交易金额，要求大于 0
     */
    public void adjustAmount(Long userId, Long ledgerId, Integer type, BigDecimal amount) {
        ledgerService.adjustAmount(userId, ledgerId, type, amount);
    }

    /**
     * 校验账本是否属于该用户，不属于时按「账本不存在」拒绝。
     */
    public void verifyOwner(Long userId, Long ledgerId) {
        ledgerService.getLedger(userId, ledgerId);
    }

    /**
     * 校验账本可写：存在、归属当前用户且未归档。
     */
    public void verifyWritable(Long userId, Long ledgerId) {
        Ledger ledger = ledgerService.getRequiredLedger(userId, ledgerId);
        if (ledger.getIsArchived() != null && ledger.getIsArchived() == 1) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "账本已归档，不能修改");
        }
    }

    /**
     * 返回用户的默认账本主键，没有账本时返回 null。
     */
    public Long findDefaultLedgerId(Long userId) {
        return ledgerService.getDefaultLedgerId(userId);
    }
}
