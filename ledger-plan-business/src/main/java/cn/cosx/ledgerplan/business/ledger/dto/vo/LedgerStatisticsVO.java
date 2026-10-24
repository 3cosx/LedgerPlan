package cn.cosx.ledgerplan.business.ledger.dto.vo;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 账本统计：累计余额、交易笔数、最近交易时间、本月收支与分类占比。
 */
@Data
public class LedgerStatisticsVO {

    private Long ledgerId;

    private BigDecimal totalInAmount;

    private BigDecimal totalOutAmount;

    private BigDecimal balance;

    private Long transactionCount;

    private LocalDateTime lastTransactionTime;

    private BigDecimal monthInAmount;

    private BigDecimal monthOutAmount;

    private BigDecimal monthBalance;

    private List<CategoryStatisticsVO> monthCategories;
}
