package cn.cosx.ledgerplan.business.plan.controller;

import cn.cosx.ledgerplan.business.idempotency.CreateReceipts;
import cn.cosx.ledgerplan.business.plan.dto.DailyPlanVO;
import cn.cosx.ledgerplan.business.plan.dto.PlanTaskRequest;
import cn.cosx.ledgerplan.business.plan.dto.PlanTaskVO;
import cn.cosx.ledgerplan.business.plan.service.PlanTaskService;
import cn.cosx.ledgerplan.common.context.UserContextHolder;
import cn.cosx.ledgerplan.common.tool.Result;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.validation.annotation.Validated;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequestMapping("/plan/tasks")
@RequiredArgsConstructor
@Validated
public class PlanTaskController {
    private final PlanTaskService taskService;

    @GetMapping
    public Result<DailyPlanVO> getDay(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        var user = UserContextHolder.getRequired();
        return Result.ok(taskService.getDay(user.userId(), date, user.hasPermission("bookkeeping:manage")));
    }

    @PostMapping
    public Result<PlanTaskVO> create(@Valid @RequestBody PlanTaskRequest request,
                                     @RequestHeader(value = CreateReceipts.HEADER, required = false) String requestId) {
        return Result.ok(taskService.create(currentUserId(), request, requestId));
    }

    @PutMapping("/{taskId}")
    public Result<PlanTaskVO> update(@PathVariable @Positive Long taskId, @Valid @RequestBody PlanTaskRequest request) {
        return Result.ok(taskService.update(currentUserId(), taskId, request));
    }

    @PatchMapping("/{taskId}/completion")
    public Result<PlanTaskVO> setCompleted(@PathVariable @Positive Long taskId,
                                          @Valid @RequestBody CompletionRequest request) {
        return Result.ok(taskService.setCompleted(currentUserId(), taskId, request.completed()));
    }

    @DeleteMapping("/{taskId}")
    public Result<Void> delete(@PathVariable @Positive Long taskId) {
        taskService.delete(currentUserId(), taskId);
        return Result.ok();
    }

    public record CompletionRequest(@NotNull Boolean completed) {
    }

    private Long currentUserId() {
        return UserContextHolder.getRequired().userId();
    }
}
