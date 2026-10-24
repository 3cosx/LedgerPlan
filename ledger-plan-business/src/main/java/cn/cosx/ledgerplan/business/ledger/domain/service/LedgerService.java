package cn.cosx.ledgerplan.business.ledger.domain.service;

import cn.cosx.ledgerplan.business.ledger.domain.convert.LedgerEntityConvertDto;
import cn.cosx.ledgerplan.business.ledger.domain.entity.Ledger;
import cn.cosx.ledgerplan.business.ledger.domain.mapper.LedgerMapper;
import cn.cosx.ledgerplan.business.ledger.dto.LedgerDTO;
import cn.cosx.ledgerplan.business.ledger.dto.LedgerListDTO;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 账本领域服务，限定当前用户的数据范围。
 */
@Service
@RequiredArgsConstructor
public class LedgerService extends ServiceImpl<LedgerMapper, Ledger> {
    private final LedgerEntityConvertDto ledgerEntityConvertDto;

    public LedgerListDTO getLedgerList(Long userId) {
        return getLedgerList(userId, false);
    }

    public LedgerListDTO getLedgerList(Long userId, boolean includeArchived) {
        var query = lambdaQuery().eq(Ledger::getUserId, userId);
        if (!includeArchived) {
            query.eq(Ledger::getIsArchived, 0);
        }
        List<Ledger> ledgers = query
                .orderByDesc(Ledger::getIsDefault)
                .orderByAsc(Ledger::getIsArchived)
                .orderByDesc(Ledger::getCreatedAt).list();
        return new LedgerListDTO(ledgerEntityConvertDto.toDtoList(ledgers));
    }

    public LedgerDTO getLedger(Long userId, Long ledgerId) {
        return ledgerEntityConvertDto.toDto(getRequiredLedger(userId, ledgerId));
    }

    /**
     * 返回用户的默认账本主键，没有账本时返回 null。
     */
    public Long getDefaultLedgerId(Long userId) {
        Ledger ledger = lambdaQuery().select(Ledger::getId)
                .eq(Ledger::getUserId, userId)
                .eq(Ledger::getIsDefault, 1)
                .one();
        return ledger == null ? null : ledger.getId();
    }

    public Ledger getRequiredLedger(Long userId, Long ledgerId) {
        Ledger ledger = lambdaQuery().eq(Ledger::getId, ledgerId).eq(Ledger::getUserId, userId).one();
        if (ledger == null) throw new BizException(CommonErrorCode.NOT_FOUND, "账本不存在");
        return ledger;
    }

    public LedgerDTO createLedger(Long userId, Ledger ledger) {
        ensureNameAvailable(userId, ledger.getLedgerName(), null);
        ledger.setUserId(userId);
        ledger.setCreateBy(userId);
        ledger.setUpdateBy(userId);
        ledger.setVersion(0);
        ledger.setIsDeleted(0);
        ledger.setIsArchived(0);
        if (ledger.getCurrency() == null || ledger.getCurrency().isBlank()) ledger.setCurrency("CNY");
        if (ledger.getTotalInAmount() == null) ledger.setTotalInAmount(BigDecimal.ZERO);
        if (ledger.getTotalOutAmount() == null) ledger.setTotalOutAmount(BigDecimal.ZERO);
        boolean hasDefaultLedger = lambdaQuery().eq(Ledger::getUserId, userId)
                .eq(Ledger::getIsDefault, 1).exists();
        ledger.setIsDefault(hasDefaultLedger ? 0 : 1);
        if (!save(ledger)) throw new BizException(CommonErrorCode.INTERNAL_ERROR, "账本创建失败");
        return ledgerEntityConvertDto.toDto(ledger);
    }

    public LedgerDTO updateLedger(Long userId, Long ledgerId, Ledger changes) {
        Ledger ledger = getRequiredLedger(userId, ledgerId);
        if (changes.getLedgerName() != null) {
            ensureNameAvailable(userId, changes.getLedgerName(), ledgerId);
            ledger.setLedgerName(changes.getLedgerName());
        }
        if (changes.getIcon() != null) ledger.setIcon(changes.getIcon());
        if (changes.getDescription() != null) ledger.setDescription(changes.getDescription());
        if (changes.getCurrency() != null) ledger.setCurrency(changes.getCurrency());
        ledger.setUpdateBy(userId);
        ledger.setUpdatedAt(null);
        if (!updateById(ledger)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "账本已变更，请刷新后重试");
        }
        return ledgerEntityConvertDto.toDto(ledger);
    }

    public void deleteLedger(Long userId, Long ledgerId) {
        Ledger ledger = getRequiredLedger(userId, ledgerId);
        if (Objects.equals(ledger.getIsDefault(), 1)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "默认账本不能删除，请先切换默认账本");
        }
        if (!removeById(ledger.getId())) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "账本已变更，请刷新后重试");
        }
    }

    /**
     * 归档账本：归档后只读，并从默认列表中移除；默认账本必须先切换。
     */
    public LedgerDTO archiveLedger(Long userId, Long ledgerId) {
        Ledger ledger = getRequiredLedger(userId, ledgerId);
        if (Objects.equals(ledger.getIsArchived(), 1)) {
            return ledgerEntityConvertDto.toDto(ledger);
        }
        if (Objects.equals(ledger.getIsDefault(), 1)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "默认账本不能归档，请先切换默认账本");
        }
        LocalDateTime now = LocalDateTime.now();
        boolean updated = lambdaUpdate().eq(Ledger::getId, ledgerId)
                .eq(Ledger::getUserId, userId)
                .eq(Ledger::getIsArchived, 0)
                .set(Ledger::getIsArchived, 1)
                .set(Ledger::getArchivedAt, now)
                .set(Ledger::getUpdateBy, userId)
                .update();
        if (!updated) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "账本已变更，请刷新后重试");
        }
        ledger.setIsArchived(1);
        ledger.setArchivedAt(now);
        return ledgerEntityConvertDto.toDto(ledger);
    }

    public LedgerDTO unarchiveLedger(Long userId, Long ledgerId) {
        Ledger ledger = getRequiredLedger(userId, ledgerId);
        if (Objects.equals(ledger.getIsArchived(), 0)) {
            return ledgerEntityConvertDto.toDto(ledger);
        }
        boolean updated = lambdaUpdate().eq(Ledger::getId, ledgerId)
                .eq(Ledger::getUserId, userId)
                .eq(Ledger::getIsArchived, 1)
                .set(Ledger::getIsArchived, 0)
                .set(Ledger::getArchivedAt, null)
                .set(Ledger::getUpdateBy, userId)
                .update();
        if (!updated) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "账本已变更，请刷新后重试");
        }
        ledger.setIsArchived(0);
        ledger.setArchivedAt(null);
        return ledgerEntityConvertDto.toDto(ledger);
    }

    /**
     * 清除用户的默认账本标记；切换默认账本时先清后设，避免唯一索引冲突。
     */
    public void clearDefault(Long userId) {
        lambdaUpdate().eq(Ledger::getUserId, userId)
                .eq(Ledger::getIsDefault, 1)
                .set(Ledger::getIsDefault, 0)
                .update();
    }

    public void markDefault(Long userId, Long ledgerId) {
        boolean updated = lambdaUpdate().eq(Ledger::getId, ledgerId)
                .eq(Ledger::getUserId, userId)
                .eq(Ledger::getIsArchived, 0)
                .set(Ledger::getIsDefault, 1)
                .set(Ledger::getUpdateBy, userId)
                .update();
        if (!updated) {
            throw new BizException(CommonErrorCode.NOT_FOUND, "账本不存在");
        }
    }

    /**
     * 按交易类型累加账本金额：1 为转入，2 为支出。
     *
     * <p>使用单条原子 SQL 累加，避免并发记账时读改写冲突；金额允许为负数用于冲回。</p>
     */
    public void adjustAmount(Long userId, Long ledgerId, Integer type, BigDecimal amountChange) {
        if (type == null) throw new BizException(CommonErrorCode.BAD_REQUEST, "交易类型不能为空");
        if (amountChange == null) throw new BizException(CommonErrorCode.BAD_REQUEST, "金额不能为空");
        if (type != 1 && type != 2) throw new BizException(CommonErrorCode.BAD_REQUEST, "未知的交易类型");
        if (amountChange.signum() == 0) return;
        if (baseMapper.adjustAmount(userId, ledgerId, type, amountChange) == 0) {
            throw new BizException(CommonErrorCode.NOT_FOUND, "账本不存在");
        }

    }

    private void ensureNameAvailable(Long userId, String name, Long excludedId) {
        var query = lambdaQuery().eq(Ledger::getUserId, userId).eq(Ledger::getLedgerName, name);
        if (excludedId != null) query.ne(Ledger::getId, excludedId);
        if (query.exists()) throw new BizException(CommonErrorCode.BAD_REQUEST, "账本名称已存在");
    }
}
