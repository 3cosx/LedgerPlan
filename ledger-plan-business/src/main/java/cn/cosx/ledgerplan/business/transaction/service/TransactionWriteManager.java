package cn.cosx.ledgerplan.business.transaction.service;

import cn.cosx.ledgerplan.business.ledger.adapter.LedgerAdapter;
import cn.cosx.ledgerplan.business.transaction.domain.entity.Transaction;
import cn.cosx.ledgerplan.business.transaction.domain.service.TransactionService;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionCreateDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionUpdateDTO;
import cn.cosx.ledgerplan.business.transaction.dto.vo.TransactionResponse;
import cn.cosx.ledgerplan.common.context.UserContextHolder;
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

    private final LedgerAdapter ledgerAdapter;
    private final TransactionService transactionService;
    private final TransactionTemplate transactionTemplate;

    public TransactionResponse create(TransactionCreateDTO dto) {
        return doExecute(dto, transaction -> {
            if (!transactionService.save(transaction)) {
                throw new BizException(CommonErrorCode.BAD_REQUEST, "交易写入失败");
            }
        });
    }

    public TransactionResponse doExecute(TransactionCreateDTO dto, Consumer<Transaction> consumer) {
        validate(dto);
        TransactionResponse transactionResponse = new TransactionResponse();
        transactionTemplate.executeWithoutResult(status -> {
            Long userId = UserContextHolder.getRequired().userId();
            Transaction transaction = Transaction.create(dto);
            transaction.setCreateBy(userId);
            transaction.setUpdateBy(userId);
            transaction.setVersion(0);
            transaction.setIsDeleted(0);
            if (transaction.getTransactionTime() == null) {
                transaction.setTransactionTime(LocalDateTime.now());
            }
            consumer.accept(transaction);
            ledgerAdapter.adjustAmount(userId, dto.getLedgerId(), dto.getType(), dto.getAmount());
            transactionResponse.setTransactionId(String.valueOf(transaction.getId()));
            transactionResponse.setSuccess(true);
        });
        return transactionResponse;
    }

    /**
     * 更新一笔交易：金额按「先冲回旧值、再记新值」折算成账本的两个金额，流水与账本同成败。
     */
    public TransactionResponse update(TransactionUpdateDTO dto) {
        validateUpdate(dto);
        TransactionResponse transactionResponse = new TransactionResponse();
        transactionTemplate.executeWithoutResult(status -> {
            Long userId = UserContextHolder.getRequired().userId();
            Transaction transaction = transactionService.getById(dto.getTransactionId());
            if (transaction == null) {
                throw new BizException(CommonErrorCode.NOT_FOUND, "交易不存在");
            }
            if (dto.getLedgerId() != null && !Objects.equals(dto.getLedgerId(), transaction.getLedgerId())) {
                throw new BizException(CommonErrorCode.BAD_REQUEST, "交易不属于该账本");
            }
            ledgerAdapter.verifyOwner(userId, transaction.getLedgerId());

            Integer oldType = transaction.getType();
            BigDecimal oldAmount = transaction.getAmount() == null ? BigDecimal.ZERO : transaction.getAmount();
            applyChanges(dto, transaction);
            adjustLedger(userId, transaction.getLedgerId(), oldType, oldAmount, transaction.getType(), transaction.getAmount());

            transaction.setUpdateBy(userId);
            transaction.setUpdatedAt(null);
            if (!transactionService.updateById(transaction)) {
                throw new BizException(CommonErrorCode.BAD_REQUEST, "交易已变更，请刷新后重试");
            }
            transactionResponse.setTransactionId(String.valueOf(transaction.getId()));
            transactionResponse.setSuccess(true);
        });
        return transactionResponse;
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
        if (dto.getAttach_url() != null) {
            transaction.setAttachUrl(dto.getAttach_url());
        }
        if (dto.getRemark() != null) {
            transaction.setRemark(dto.getRemark());
        }
    }

    private void validate(TransactionCreateDTO dto) {
        if (dto == null || dto.getLedgerId() == null) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "账本不能为空");
        }
        if (dto.getType() == null || (dto.getType() != 1 && dto.getType() != 2)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "交易类型只能是 1（转入）或 2（支出）");
        }
        BigDecimal amount = dto.getAmount();
        if (amount == null || amount.signum() <= 0) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "金额必须大于 0");
        }
    }

    private void validateUpdate(TransactionUpdateDTO dto) {
        if (dto == null || dto.getTransactionId() == null) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "交易主键不能为空");
        }
        if (dto.getType() == null || (dto.getType() != 1 && dto.getType() != 2)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "交易类型只能是 1（转入）或 2（支出）");
        }
        BigDecimal amount = dto.getAmount();
        if (amount == null || amount.signum() <= 0) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "金额必须大于 0");
        }
    }
}
