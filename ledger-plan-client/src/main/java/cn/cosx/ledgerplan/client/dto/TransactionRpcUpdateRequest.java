package cn.cosx.ledgerplan.client.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class TransactionRpcUpdateRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long transactionId;

    private Long ledgerId;

    private Integer type;

    private Long categoryId;

    private Long sourceAccountId;

    private Long destinationAccountId;

    private BigDecimal amount;

    private LocalDateTime transactionTime;

    private String tags;

    private String attachUrl;

    private String remark;
}
