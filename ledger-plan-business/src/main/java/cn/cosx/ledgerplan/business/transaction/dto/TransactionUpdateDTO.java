package cn.cosx.ledgerplan.business.transaction.dto;

import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 交易更新的内部入参：金额相关的字段为全量覆盖，文本字段为 null 时表示不修改。
 *
 * <p>流水所属账本不可变更，{@code ledgerId} 只用于校验归属，不参与落库。</p>
 */
@Data
public class TransactionUpdateDTO {

    private Long transactionId;

    private Long ledgerId;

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
