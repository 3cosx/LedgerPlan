package cn.cosx.ledgerplan.business.transaction.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 账本流水的聚合统计，用于账本统计接口。
 */
@Data
public class TransactionStatisticsDTO {

    private Long transactionCount;

    private BigDecimal totalInAmount;

    private BigDecimal totalOutAmount;

    private LocalDateTime lastTransactionTime;

    private BigDecimal monthInAmount;

    private BigDecimal monthOutAmount;
}
