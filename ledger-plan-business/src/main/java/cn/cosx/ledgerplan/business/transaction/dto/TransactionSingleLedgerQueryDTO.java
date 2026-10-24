package cn.cosx.ledgerplan.business.transaction.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class TransactionSingleLedgerQueryDTO {

    private Long userId;

    private Long ledgerId;

    private Integer type;

    private Long categoryId;

    private Integer payChannel;

    private String keyword;

    private BigDecimal minAmount;

    private BigDecimal maxAmount;

    private List<String> tags;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    private LocalDateTime lastTransactionTime;

    private Long lastTransactionId;

    private Integer size;
}
