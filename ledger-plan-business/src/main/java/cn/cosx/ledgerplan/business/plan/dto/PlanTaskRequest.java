package cn.cosx.ledgerplan.business.plan.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

public record PlanTaskRequest(
        @NotBlank @Size(max = 120) String title,
        @NotNull LocalDate plannedDate,
        LocalTime startTime,
        @Size(max = 255) String location,
        @PositiveOrZero @Digits(integer = 16, fraction = 2) BigDecimal estimatedCost,
        @Pattern(regexp = "[A-Z]{3}") String currency) {
}
