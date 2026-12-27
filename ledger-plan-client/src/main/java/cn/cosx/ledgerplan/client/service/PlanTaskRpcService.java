package cn.cosx.ledgerplan.client.service;

import cn.cosx.ledgerplan.client.dto.DailyPlanRpcDTO;
import cn.cosx.ledgerplan.client.dto.PlanTaskRpcDTO;
import cn.cosx.ledgerplan.client.dto.PlanTaskRpcRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.time.LocalDate;

public interface PlanTaskRpcService {
    /** 调用方只在已授予记账权限时请求实际支出。 */
    DailyPlanRpcDTO getDay(@NotNull @Positive Long userId, @NotNull LocalDate date, boolean includeExpenses);

    PlanTaskRpcDTO create(@NotNull @Positive Long userId, @NotNull @Valid PlanTaskRpcRequest request,
                          @NotNull String requestId);

    PlanTaskRpcDTO update(@NotNull @Positive Long userId, @NotNull @Positive Long taskId,
                          @NotNull @Valid PlanTaskRpcRequest request);

    PlanTaskRpcDTO setCompleted(@NotNull @Positive Long userId, @NotNull @Positive Long taskId, boolean completed);

    void delete(@NotNull @Positive Long userId, @NotNull @Positive Long taskId);
}
