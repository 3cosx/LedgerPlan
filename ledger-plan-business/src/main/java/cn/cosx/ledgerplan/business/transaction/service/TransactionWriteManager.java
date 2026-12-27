package cn.cosx.ledgerplan.business.transaction.service;

import cn.cosx.ledgerplan.business.account.service.AccountService;
import cn.cosx.ledgerplan.business.category.adapter.CategoryAdapter;
import cn.cosx.ledgerplan.business.idempotency.CreateReceipts;
import cn.cosx.ledgerplan.business.ledger.adapter.LedgerAdapter;
import cn.cosx.ledgerplan.business.plan.service.PlanTaskService;
import cn.cosx.ledgerplan.business.transaction.domain.TransactionDetails;
import cn.cosx.ledgerplan.business.transaction.persistence.TransactionRow;
import cn.cosx.ledgerplan.business.transaction.persistence.TransactionRepository;
import cn.cosx.ledgerplan.common.enums.TransactionTypeEnum;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Objects;

@Component
@RequiredArgsConstructor
public class TransactionWriteManager {
    private final LedgerAdapter ledgerAdapter;
    private final CategoryAdapter categoryAdapter;
    private final AccountService accountService;
    private final TransactionRepository transactionRepository;
    private final PlanTaskService planTaskService;
    private final CreateReceipts receipts;

    @Transactional
    public Long create(Long userId, Long ledgerId, TransactionDetails details, Long planTaskId, String requestId) {
        var fields = new Object[]{ledgerId, planTaskId, details.type(), details.categoryId(), details.sourceAccountId(),
                details.destinationAccountId(), details.amount() == null ? null : details.amount().stripTrailingZeros(),
                details.transactionTime(), details.tags(), details.attachUrl(), details.remark()};
        return receipts.execute(userId, CreateReceipts.Operation.TRANSACTION, requestId, fields,
                () -> insert(userId, ledgerId, details, planTaskId));
    }

    private long insert(Long userId, Long ledgerId, TransactionDetails details, Long planTaskId) {
        ledgerAdapter.lockShared(userId, ledgerId);
        TransactionRow transaction = new TransactionRow();
        transaction.setLedgerId(ledgerId);
        transaction.setPlanTaskId(planTaskId);
        transaction.setCreateBy(userId);
        transaction.setUpdateBy(userId);
        transaction.setVersion(0);
        transaction.setIsDeleted(0);
        applyDetails(transaction, details);
        if (planTaskId != null) {
            planTaskService.requireForExpense(userId, planTaskId);
        }
        if (!transactionRepository.save(transaction)) {
            throw new BizException(CommonErrorCode.INTERNAL_ERROR, "交易写入失败");
        }
        return transaction.getId();
    }

    @Transactional
    public Long update(Long userId, Long ledgerId, Long transactionId, TransactionDetails details) {
        ledgerAdapter.lockWritable(userId, ledgerId);
        TransactionRow transaction = transactionRepository.getById(transactionId);
        if (transaction == null || !Objects.equals(ledgerId, transaction.getLedgerId())) {
            throw new BizException(CommonErrorCode.NOT_FOUND, "交易不存在");
        }
        applyDetails(transaction, details);
        transaction.setUpdateBy(userId);
        transaction.setUpdatedAt(null);
        if (!transactionRepository.updateById(transaction)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "交易已变更，请刷新后重试");
        }
        return transaction.getId();
    }

    @Transactional
    public void delete(Long userId, Long transactionId) {
        TransactionRow transaction = transactionRepository.getIncludingDeleted(userId, transactionId);
        if (transaction == null) {
            throw new BizException(CommonErrorCode.NOT_FOUND, "交易不存在");
        }
        if (Objects.equals(transaction.getIsDeleted(), 1)) {
            return;
        }
        ledgerAdapter.lockWritable(userId, transaction.getLedgerId());
        transactionRepository.removeById(transactionId);
    }

    private void applyDetails(TransactionRow transaction, TransactionDetails details) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime effectiveTime = details.transactionTime();
        if (effectiveTime == null) {
            effectiveTime = transaction.getTransactionTime();
        }
        if (effectiveTime == null) {
            effectiveTime = now;
        }
        TransactionTypeEnum type = details.validate(effectiveTime, now);
        if (transaction.getPlanTaskId() != null && type != TransactionTypeEnum.EXPENSE) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "只有支出可以关联日程任务");
        }
        Long ledgerId = transaction.getLedgerId();
        if (type != TransactionTypeEnum.TRANSFER) {
            categoryAdapter.verifyForTransaction(ledgerId, details.categoryId(), type.getCode());
        }
        if (details.sourceAccountId() != null) {
            accountService.requireActive(ledgerId, details.sourceAccountId());
        }
        if (details.destinationAccountId() != null) {
            accountService.requireActive(ledgerId, details.destinationAccountId());
        }

        transaction.setType(type.getCode());
        transaction.setCategoryId(details.categoryId());
        transaction.setSourceAccountId(details.sourceAccountId());
        transaction.setDestinationAccountId(details.destinationAccountId());
        transaction.setAmount(details.amount());
        transaction.setTransactionTime(effectiveTime);
        if (details.tags() != null) {
            transaction.setTags(details.tags());
        }
        if (details.attachUrl() != null) {
            transaction.setAttachUrl(details.attachUrl());
        }
        if (details.remark() != null) {
            transaction.setRemark(details.remark());
        }
    }
}
