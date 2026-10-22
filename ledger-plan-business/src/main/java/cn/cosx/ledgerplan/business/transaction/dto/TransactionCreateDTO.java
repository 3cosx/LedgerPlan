package cn.cosx.ledgerplan.business.transaction.dto;

import lombok.Data;

import java.math.BigDecimal;

@Data
public class TransactionCreateDTO extends TransactionBaserUpdate {

    private Integer type;

    private Long categoryId;

    private Integer payChannel;

    private BigDecimal amount;

    private String attach_url;

    private String remark;

    private String description;
}
