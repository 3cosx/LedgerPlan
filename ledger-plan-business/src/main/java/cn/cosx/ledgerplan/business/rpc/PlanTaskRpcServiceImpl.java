package cn.cosx.ledgerplan.business.rpc;

import cn.cosx.ledgerplan.business.plan.dto.PlanTaskRequest;
import cn.cosx.ledgerplan.business.plan.dto.PlanTaskVO;
import cn.cosx.ledgerplan.business.plan.service.PlanTaskService;
import cn.cosx.ledgerplan.client.dto.DailyPlanRpcDTO;
import cn.cosx.ledgerplan.client.dto.PlanTaskRpcDTO;
import cn.cosx.ledgerplan.client.dto.PlanTaskRpcRequest;
import cn.cosx.ledgerplan.client.service.PlanTaskRpcService;
import lombok.RequiredArgsConstructor;
import org.apache.dubbo.config.annotation.DubboService;
import org.springframework.validation.annotation.Validated;

import java.time.LocalDate;

@DubboService(retries = 0)
@Validated
@RequiredArgsConstructor
public class PlanTaskRpcServiceImpl implements PlanTaskRpcService {
    private final PlanTaskService taskService;

    @Override
    public DailyPlanRpcDTO getDay(Long userId, LocalDate date, boolean includeExpenses) {
        var day = taskService.getDay(userId, date, includeExpenses);
        var expenses = day.expenses().stream().map(item -> new DailyPlanRpcDTO.Expense(
                item.taskId(), item.actualCost(), item.currency(), item.transactionCount())).toList();
        return new DailyPlanRpcDTO(day.date(), day.tasks().stream().map(this::toRpc).toList(),
                day.estimatedTotals(), expenses);
    }

    @Override
    public PlanTaskRpcDTO create(Long userId, PlanTaskRpcRequest request,
                                 String requestId) {
        return toRpc(taskService.create(userId, toRequest(request), requestId));
    }

    @Override
    public PlanTaskRpcDTO update(Long userId, Long taskId, PlanTaskRpcRequest request) {
        return toRpc(taskService.update(userId, taskId, toRequest(request)));
    }

    @Override
    public PlanTaskRpcDTO setCompleted(Long userId, Long taskId, boolean completed) {
        return toRpc(taskService.setCompleted(userId, taskId, completed));
    }

    @Override
    public void delete(Long userId, Long taskId) {
        taskService.delete(userId, taskId);
    }

    private PlanTaskRequest toRequest(PlanTaskRpcRequest request) {
        return new PlanTaskRequest(request.getTitle(), request.getPlannedDate(), request.getStartTime(),
                request.getLocation(), request.getEstimatedCost(), request.getCurrency());
    }

    private PlanTaskRpcDTO toRpc(PlanTaskVO task) {
        return new PlanTaskRpcDTO(task.id(), task.title(), task.plannedDate(), task.startTime(),
                task.location(), task.estimatedCost(), task.currency(), task.completed());
    }
}
