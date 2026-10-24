package cn.cosx.ledgerplan.business.transaction.service;

import cn.cosx.ledgerplan.business.category.adapter.CategoryAdapter;
import cn.cosx.ledgerplan.business.ledger.adapter.LedgerAdapter;
import cn.cosx.ledgerplan.business.transaction.domain.entity.Transaction;
import cn.cosx.ledgerplan.business.transaction.domain.service.TransactionService;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionCreateDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionUpdateDTO;
import cn.cosx.ledgerplan.business.transaction.dto.vo.TransactionResponse;
import cn.cosx.ledgerplan.common.enums.PayChannelEnum;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Objects;
import java.util.function.Consumer;

/**
 * 交易写入口的事务编排：落流水 + 同步账本的转入/支出金额，两者同成败。
 */
@Component
@RequiredArgsConstructor
public class TransactionWriteManager {

    private static final int MAX_FUTURE_MINUTES = 5;

    private final LedgerAdapter ledgerAdapter;
    private final CategoryAdapter categoryAdapter;
    private final TransactionService transactionService;
    private final TransactionTemplate transactionTemplate;

    public TransactionResponse create(Long userId, TransactionCreateDTO dto) {
        return doExecute(userId, dto, transaction -> {
            if (!transactionService.save(transaction)) {
                throw new BizException(CommonErrorCode.BAD_REQUEST, "交易写入失败");
            }
        });
    }

    public TransactionResponse doExecute(Long userId, TransactionCreateDTO dto, Consumer<Transaction> consumer) {
        validate(dto);
        TransactionResponse transactionResponse = new TransactionResponse();
        transactionTemplate.executeWithoutResult(status -> {
            Transaction transaction = Transaction.create(dto);
            transaction.setCreateBy(userId);
            transaction.setUpdateBy(userId);
            transaction.setVersion(0);
            transaction.setIsDeleted(0);
            normalizeTransactionTime(transaction);
            ledgerAdapter.verifyWritable(userId, dto.getLedgerId());
            categoryAdapter.verifyForTransaction(dto.getLedgerId(), dto.getCategoryId(), dto.getType());
            consumer.accept(transaction);
            ledgerAdapter.adjustAmount(userId, dto.getLedgerId(), dto.getType(), dto.getAmount());
            transactionResponse.setTransactionId(transaction.getId());
            transactionResponse.setSuccess(true);
        });
        return transactionResponse;
    }

    /**
     * 更新一笔交易：金额按「先冲回旧值、再记新值」折算成账本的两个金额，流水与账本同成败。
     */
    public TransactionResponse update(Long userId, TransactionUpdateDTO dto) {
        validateUpdate(dto);
        TransactionResponse transactionResponse = new TransactionResponse();
        transactionTemplate.executeWithoutResult(status -> {
            Transaction transaction = transactionService.getById(dto.getTransactionId());
            if (transaction == null) {
                throw new BizException(CommonErrorCode.NOT_FOUND, "交易不存在");
            }
            if (dto.getLedgerId() != null && !Objects.equals(dto.getLedgerId(), transaction.getLedgerId())) {
                throw new BizException(CommonErrorCode.BAD_REQUEST, "交易不属于该账本");
            }
            ledgerAdapter.verifyWritable(userId, transaction.getLedgerId());

            Integer oldType = transaction.getType();
            BigDecimal oldAmount = transaction.getAmount() == null ? BigDecimal.ZERO : transaction.getAmount();
            applyChanges(dto, transaction);
            normalizeTransactionTime(transaction);
            categoryAdapter.verifyForTransaction(transaction.getLedgerId(), transaction.getCategoryId(),
                    transaction.getType());
            adjustLedger(userId, transaction.getLedgerId(), oldType, oldAmount, transaction.getType(), transaction.getAmount());

            transaction.setUpdateBy(userId);
            transaction.setUpdatedAt(null);
            if (!transactionService.updateById(transaction)) {
                throw new BizException(CommonErrorCode.BAD_REQUEST, "交易已变更，请刷新后重试");
            }
            transactionResponse.setTransactionId(transaction.getId());
            transactionResponse.setSuccess(true);
        });
        return transactionResponse;
    }

    /**
     * 逻辑删除交易，并冲回该笔交易对账本金额的影响。
     *
     * <p>幂等：已删除或并发删除的流水直接返回成功；先删流水再冲回金额，
     * 只有真正删掉记录的一次调用才调整账本，避免重复冲回。</p>
     */
    public void delete(Long userId, Long transactionId) {
        transactionTemplate.executeWithoutResult(status -> {
            Transaction transaction = transactionService.getIncludingDeleted(userId, transactionId);
            if (transaction == null) {
                throw new BizException(CommonErrorCode.NOT_FOUND, "交易不存在");
            }
            if (Objects.equals(transaction.getIsDeleted(), 1)) {
                return;
            }
            ledgerAdapter.verifyWritable(userId, transaction.getLedgerId());
            if (!transactionService.removeById(transactionId)) {
                return;
            }
            BigDecimal amount = transaction.getAmount() == null ? BigDecimal.ZERO : transaction.getAmount();
            if (amount.signum() != 0) {
                ledgerAdapter.adjustAmount(userId, transaction.getLedgerId(), transaction.getType(), amount.negate());
            }
        });
    }

    private void adjustLedger(Long userId, Long ledgerId, Integer oldType, BigDecimal oldAmount,
                              Integer newType, BigDecimal newAmount) {
        if (Objects.equals(oldType, newType)) {
            BigDecimal delta = newAmount.subtract(oldAmount);
            if (delta.signum() != 0) {
                ledgerAdapter.adjustAmount(userId, ledgerId, newType, delta);
            }
            return;
        }
        ledgerAdapter.adjustAmount(userId, ledgerId, oldType, oldAmount.negate());
        ledgerAdapter.adjustAmount(userId, ledgerId, newType, newAmount);
    }

    private void applyChanges(TransactionUpdateDTO dto, Transaction transaction) {
        if (dto.getType() != null) {
            transaction.setType(dto.getType());
        }
        if (dto.getCategoryId() != null) {
            transaction.setCategoryId(dto.getCategoryId());
        }
        if (dto.getPayChannel() != null) {
            transaction.setPayChannel(dto.getPayChannel());
        }
        if (dto.getAmount() != null) {
            transaction.setAmount(dto.getAmount());
        }
        if (dto.getTransactionTime() != null) {
            transaction.setTransactionTime(dto.getTransactionTime());
        }
        if (dto.getTags() != null) {
            transaction.setTags(dto.getTags());
        }
        if (dto.getAttach_url() != null) {
            transaction.setAttachUrl(dto.getAttach_url());
        }
        if (dto.getRemark() != null) {
            transaction.setRemark(dto.getRemark());
        }
    }

    private void normalizeTransactionTime(Transaction transaction) {
        LocalDateTime now = LocalDateTime.now();
        if (transaction.getTransactionTime() == null) {
            transaction.setTransactionTime(now);
            return;
        }
        if (transaction.getTransactionTime().isAfter(now.plusMinutes(MAX_FUTURE_MINUTES))) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "交易时间不能晚于当前时间");
        }
    }

    private void validate(TransactionCreateDTO dto) {
        if (dto == null || dto.getLedgerId() == null) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "账本不能为空");
        }
        validateType(dto.getType());
        validatePayChannel(dto.getPayChannel());
        BigDecimal amount = dto.getAmount();
        if (amount == null || amount.signum() <= 0) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "金额必须大于 0");
        }
    }

    private void validateUpdate(TransactionUpdateDTO dto) {
        if (dto == null || dto.getTransactionId() == null) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "交易主键不能为空");
        }
        validateType(dto.getType());
        validatePayChannel(dto.getPayChannel());
        BigDecimal amount = dto.getAmount();
        if (amount == null || amount.signum() <= 0) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "金额必须大于 0");
        }
    }

    private void validateType(Integer type) {
        if (type == null || (type != 1 && type != 2)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "交易类型只能是 1（转入）或 2（支出）");
        }
    }

    private void validatePayChannel(Integer payChannel) {
        if (PayChannelEnum.getByCode(payChannel) == null) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "支付渠道不合法");
        }
    }
}
