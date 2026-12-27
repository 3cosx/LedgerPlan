package cn.cosx.ledgerplan.client.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.io.Serial;
import java.io.Serializable;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

@Data
@NoArgsConstructor
@AllArgsConstructor
public class PlanTaskRpcDTO implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    private Long id;
    private String title;
    private LocalDate plannedDate;
    private LocalTime startTime;
    private String location;
    private BigDecimal estimatedCost;
    private String currency;
    private boolean completed;
}
