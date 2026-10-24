package cn.cosx.ledgerplan.client.dto;

import lombok.Data;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class LedgerRpcDTO implements Serializable {

    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;

    private String ledgerName;

    private String icon;

    private String description;

    private String currency;

    private BigDecimal totalInAmount;

    private BigDecimal totalOutAmount;

    private Integer isDefault;

    private Integer isArchived;

    private LocalDateTime archivedAt;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
