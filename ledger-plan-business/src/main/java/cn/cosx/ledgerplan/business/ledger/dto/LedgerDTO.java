package cn.cosx.ledgerplan.business.ledger.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class LedgerDTO {

    private Long id;

    private String ledgerName;

    private String icon;

    private String description;

    private String currency;

    /**
     * 转入金额。
     */
    private BigDecimal totalInAmount;

    /**
     * 支出金额。
     */
    private BigDecimal totalOutAmount;

    private Integer isDefault;

    private Integer isArchived;

    private LocalDateTime archivedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
