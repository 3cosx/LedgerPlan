package cn.cosx.ledgerplan.client.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class TransactionRpcDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private Long ledgerId;

    private Long planTaskId;

    private String ledgerName;

    private Long categoryId;

    private String categoryName;

    private Integer type;

    private String typeDesc;

    private Long sourceAccountId;

    private Long destinationAccountId;

    private BigDecimal amount;

    private LocalDateTime transactionTime;

    private String remark;

    private String tags;

    private String attachUrl;
}
