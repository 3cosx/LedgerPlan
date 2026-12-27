package cn.cosx.ledgerplan.client.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

@Data
public class TransactionRpcQuery implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long ledgerId;

    private Long planTaskId;

    private Integer type;

    private Long categoryId;

    private Long accountId;

    /**
     * 关键字，匹配备注或标签。
     */
    private String keyword;

    private BigDecimal minAmount;

    private BigDecimal maxAmount;

    /**
     * 标签筛选，多个标签之间为 AND 关系。
     */
    private List<String> tags;

    private LocalDateTime startTime;

    private LocalDateTime endTime;

    /**
     * 复合游标：上一页最后一条流水的交易时间，与 lastTransactionId 必须同时传。
     */
    private LocalDateTime lastTransactionTime;

    private Long lastTransactionId;

    private Integer size;
}
