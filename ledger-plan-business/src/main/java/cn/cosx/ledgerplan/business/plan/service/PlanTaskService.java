package cn.cosx.ledgerplan.business.plan.service;

import cn.cosx.ledgerplan.business.idempotency.CreateReceipts;
import cn.cosx.ledgerplan.business.plan.dto.DailyPlanVO;
import cn.cosx.ledgerplan.business.plan.dto.PlanTaskRequest;
import cn.cosx.ledgerplan.business.plan.dto.PlanTaskVO;
import cn.cosx.ledgerplan.business.plan.persistence.PlanTask;
import cn.cosx.ledgerplan.business.plan.persistence.PlanTaskMapper;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Currency;
import java.util.List;
import java.util.TreeMap;

@Service
@RequiredArgsConstructor
public class PlanTaskService {
    private final PlanTaskMapper taskMapper;
    private final CreateReceipts receipts;

    @Transactional(readOnly = true)
    public DailyPlanVO getDay(Long userId, LocalDate date, boolean includeExpenses) {
        validateDate(date);
        var tasks = taskMapper.listDay(userId, date).stream().map(this::toVO).toList();
        var estimatedTotals = new TreeMap<String, BigDecimal>();
        for (PlanTaskVO task : tasks) {
            if (task.estimatedCost() != null) {
                estimatedTotals.merge(task.currency(), task.estimatedCost(), BigDecimal::add);
            }
        }
        return new DailyPlanVO(date, tasks, estimatedTotals, includeExpenses && !tasks.isEmpty()
                ? taskMapper.listExpenses(userId, date) : List.of());
    }

    @Transactional
    public PlanTaskVO create(Long userId, PlanTaskRequest request, String requestId) {
        PlanTask task = new PlanTask();
        task.setUserId(userId);
        applyDetails(task, request);
        if (requestId == null) {
            taskMapper.insert(task);
        } else {
            var fields = new Object[]{task.getTitle(), task.getPlannedDate(), task.getStartTime(), task.getLocation(),
                    task.getEstimatedCost() == null ? null : task.getEstimatedCost().stripTrailingZeros(), task.getCurrency()};
            task.setId(receipts.execute(userId, CreateReceipts.Operation.TASK, requestId, fields, () -> {
                taskMapper.insert(task);
                return task.getId();
            }));
        }
        return toVO(task);
    }

    @Transactional
    public PlanTaskVO update(Long userId, Long taskId, PlanTaskRequest request) {
        PlanTask task = getRequiredForUpdate(userId, taskId);
        applyDetails(task, request);
        taskMapper.updateById(task);
        return toVO(task);
    }

    @Transactional
    public PlanTaskVO setCompleted(Long userId, Long taskId, boolean completed) {
        PlanTask task = getRequiredForUpdate(userId, taskId);
        task.setCompleted(completed);
        taskMapper.updateById(task);
        return toVO(task);
    }

    public void delete(Long userId, Long taskId) {
        int deleted = taskMapper.delete(Wrappers.lambdaQuery(PlanTask.class)
                .eq(PlanTask::getUserId, userId).eq(PlanTask::getId, taskId));
        if (deleted == 0) {
            throw new BizException(CommonErrorCode.NOT_FOUND, "任务不存在");
        }
    }

    public void requireForExpense(Long userId, Long taskId) {
        getRequiredForUpdate(userId, taskId);
    }

    private PlanTask getRequiredForUpdate(Long userId, Long taskId) {
        PlanTask task = taskMapper.findForUpdate(userId, taskId);
        if (task == null) {
            throw new BizException(CommonErrorCode.NOT_FOUND, "任务不存在");
        }
        return task;
    }

    private void applyDetails(PlanTask task, PlanTaskRequest request) {
        validateDate(request.plannedDate());
        validateEstimate(request.estimatedCost(), request.currency());
        task.setTitle(request.title().strip());
        task.setPlannedDate(request.plannedDate());
        task.setStartTime(request.startTime() == null ? null : request.startTime().withNano(0));
        String location = request.location();
        task.setLocation(location == null || location.isBlank() ? null : location.strip());
        task.setEstimatedCost(request.estimatedCost());
        task.setCurrency(request.currency());
    }

    private void validateDate(LocalDate date) {
        if (date.getYear() < 1000 || date.getYear() > 9999) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "计划日期必须在 MySQL 日期范围内");
        }
    }

    private void validateEstimate(BigDecimal cost, String currency) {
        if ((cost == null) != (currency == null)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "预计花费和币种需同时填写");
        }
        if (currency != null) {
            try {
                Currency.getInstance(currency);
            } catch (IllegalArgumentException ex) {
                throw new BizException(CommonErrorCode.BAD_REQUEST, "币种不合法");
            }
        }
    }

    private PlanTaskVO toVO(PlanTask task) {
        return new PlanTaskVO(task.getId(), task.getTitle(), task.getPlannedDate(), task.getStartTime(),
                task.getLocation(), task.getEstimatedCost(), task.getCurrency(), task.isCompleted());
    }
}
