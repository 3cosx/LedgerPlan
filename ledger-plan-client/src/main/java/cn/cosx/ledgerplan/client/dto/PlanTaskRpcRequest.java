package cn.cosx.ledgerplan.client.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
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
public class PlanTaskRpcRequest implements Serializable {
    @Serial
    private static final long serialVersionUID = 1L;

    @NotBlank
    @Size(max = 120)
    private String title;

    @NotNull
    private LocalDate plannedDate;

    private LocalTime startTime;

    @Size(max = 255)
    private String location;

    @PositiveOrZero
    @Digits(integer = 16, fraction = 2)
    private BigDecimal estimatedCost;

    @Pattern(regexp = "[A-Z]{3}")
    private String currency;
}
