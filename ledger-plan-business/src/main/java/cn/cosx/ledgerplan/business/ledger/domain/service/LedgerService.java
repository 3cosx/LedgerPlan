package cn.cosx.ledgerplan.business.ledger.domain.service;

import cn.cosx.ledgerplan.business.ledger.domain.convert.LedgerEntityConvertDto;
import cn.cosx.ledgerplan.business.ledger.domain.entity.Ledger;
import cn.cosx.ledgerplan.business.ledger.domain.mapper.LedgerMapper;
import cn.cosx.ledgerplan.business.ledger.dto.LedgerDTO;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;

@Service
@RequiredArgsConstructor
public class LedgerService extends ServiceImpl<LedgerMapper, Ledger> {
    private final LedgerEntityConvertDto ledgerEntityConvertDto;

    public LedgerDTO findLedger(Long userId) {
        return ledgerEntityConvertDto.toDto(baseMapper.findWithAmounts(userId, null));
    }

    public Long findLedgerId(Long userId) {
        Ledger ledger = lambdaQuery().select(Ledger::getId).eq(Ledger::getUserId, userId).one();
        return ledger == null ? null : ledger.getId();
    }

    public LedgerDTO getLedger(Long userId, Long ledgerId) {
        Ledger ledger = baseMapper.findWithAmounts(userId, ledgerId);
        if (ledger == null) {
            throw new BizException(CommonErrorCode.NOT_FOUND, "账本不存在");
        }
        return ledgerEntityConvertDto.toDto(ledger);
    }

    public Ledger getRequiredLedger(Long userId, Long ledgerId) {
        return getRequiredLedger(userId, ledgerId, null);
    }

    public Ledger getRequiredLedgerForUpdate(Long userId, Long ledgerId) {
        return getRequiredLedger(userId, ledgerId, "FOR UPDATE");
    }

    public Ledger getRequiredLedgerForShare(Long userId, Long ledgerId) {
        return getRequiredLedger(userId, ledgerId, "FOR SHARE");
    }

    private Ledger getRequiredLedger(Long userId, Long ledgerId, String lockClause) {
        Ledger ledger = lambdaQuery().eq(Ledger::getId, ledgerId).eq(Ledger::getUserId, userId)
                .last(lockClause != null, lockClause).one();
        if (ledger == null) {
            throw new BizException(CommonErrorCode.NOT_FOUND, "账本不存在");
        }
        return ledger;
    }

    public LedgerDTO createLedger(Long userId, Ledger ledger) {
        ledger.setUserId(userId);
        ledger.setCreateBy(userId);
        ledger.setUpdateBy(userId);
        ledger.setVersion(0);
        if (ledger.getCurrency() == null) {
            ledger.setCurrency("CNY");
        }
        ledger.setTotalInAmount(BigDecimal.ZERO);
        ledger.setTotalOutAmount(BigDecimal.ZERO);
        if (!save(ledger)) {
            throw new BizException(CommonErrorCode.INTERNAL_ERROR, "账本创建失败");
        }
        return ledgerEntityConvertDto.toDto(ledger);
    }

    public LedgerDTO updateLedger(Long userId, Long ledgerId, Ledger changes) {
        Ledger ledger = getRequiredLedgerForUpdate(userId, ledgerId);
        if (changes.getLedgerName() != null) {
            ledger.setLedgerName(changes.getLedgerName());
        }
        if (changes.getIcon() != null) ledger.setIcon(changes.getIcon());
        if (changes.getDescription() != null) ledger.setDescription(changes.getDescription());
        if (changes.getCurrency() != null && !changes.getCurrency().equals(ledger.getCurrency())) {
            if (baseMapper.hasFinancialRecords(ledgerId)) {
                throw new BizException(CommonErrorCode.BAD_REQUEST, "有流水或预算的账本不能更改币种");
            }
            ledger.setCurrency(changes.getCurrency());
        }
        ledger.setUpdateBy(userId);
        ledger.setUpdatedAt(null);
        if (!updateById(ledger)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "账本已变更，请刷新后重试");
        }
        return getLedger(userId, ledgerId);
    }
}
