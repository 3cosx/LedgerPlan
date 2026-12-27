package cn.cosx.ledgerplan.client.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class TransactionRpcCreateRequest implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long ledgerId;

    private Long planTaskId;

    /**
     * 1 收入，2 支出，3 转账。
     */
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
