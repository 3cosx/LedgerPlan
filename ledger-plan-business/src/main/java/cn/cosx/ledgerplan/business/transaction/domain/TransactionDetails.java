package cn.cosx.ledgerplan.business.transaction.domain;

import cn.cosx.ledgerplan.common.enums.TransactionTypeEnum;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;

public record TransactionDetails(Integer type, Long categoryId, Long sourceAccountId, Long destinationAccountId,
                                 BigDecimal amount, LocalDateTime transactionTime, String tags, String attachUrl,
                                 String remark) {
    private static final int MAX_FUTURE_MINUTES = 5;
    private static final BigDecimal MAX_AMOUNT = new BigDecimal("9999999999999999.99");

    public TransactionTypeEnum validate(LocalDateTime effectiveTime, LocalDateTime now) {
        if (amount == null || amount.signum() <= 0 || amount.compareTo(MAX_AMOUNT) > 0 || amount.scale() > 2) {
            throw invalid("金额超出范围或精度超过两位小数");
        }
        if (effectiveTime.isAfter(now.plusMinutes(MAX_FUTURE_MINUTES))) {
            throw invalid("交易时间不能晚于当前时间");
        }
        TransactionTypeEnum transactionType = TransactionTypeEnum.getByCode(type);
        if (transactionType == null) {
            throw invalid("交易类型不合法");
        }
        switch (transactionType) {
            case INCOME -> {
                if (sourceAccountId != null || destinationAccountId == null) {
                    throw invalid("收入必须指定转入账户");
                }
            }
            case EXPENSE -> {
                if (sourceAccountId == null || destinationAccountId != null) {
                    throw invalid("支出必须指定转出账户");
                }
            }
            case TRANSFER -> {
                if (sourceAccountId == null || destinationAccountId == null
                        || sourceAccountId.equals(destinationAccountId) || categoryId != null) {
                    throw invalid("转账需要两个不同的账户，分类须为空");
                }
            }
        }
        if (transactionType != TransactionTypeEnum.TRANSFER && categoryId == null) {
            throw invalid("分类不能为空");
        }
        return transactionType;
    }

    private static BizException invalid(String message) {
        return new BizException(CommonErrorCode.BAD_REQUEST, message);
    }
}
