package cn.cosx.ledgerplan.business.transaction.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class TransactionCreateDTO extends TransactionBaserUpdate {

    private Integer type;

    private Long categoryId;

    private Integer payChannel;

    private BigDecimal amount;

    private LocalDateTime transactionTime;

    private String tags;

    private String attach_url;

    private String remark;

    private String description;
}
