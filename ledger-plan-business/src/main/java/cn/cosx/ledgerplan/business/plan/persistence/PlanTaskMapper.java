package cn.cosx.ledgerplan.business.plan.persistence;

import cn.cosx.ledgerplan.business.plan.dto.TaskExpenseVO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDate;
import java.util.List;

public interface PlanTaskMapper extends BaseMapper<PlanTask> {
    @Select("""
            SELECT id, title, planned_date, start_time, location, estimated_cost, currency, completed
            FROM plan_task
            WHERE user_id = #{userId} AND planned_date = #{date} AND is_deleted = 0
            ORDER BY start_time IS NULL, start_time, id
            """)
    List<PlanTask> listDay(@Param("userId") Long userId, @Param("date") LocalDate date);

    @Select("""
            SELECT p.id AS task_id, SUM(t.amount) AS actual_cost, l.currency, COUNT(*) AS transaction_count
            FROM plan_task p
            JOIN ledger l ON l.user_id = p.user_id
            JOIN `transaction` t ON t.plan_task_id = p.id AND t.ledger_id = l.id
            WHERE p.user_id = #{userId} AND p.planned_date = #{date} AND p.is_deleted = 0
              AND t.is_deleted = 0 AND t.type = 2
            GROUP BY p.id, l.currency
            ORDER BY p.id
            """)
    List<TaskExpenseVO> listExpenses(@Param("userId") Long userId, @Param("date") LocalDate date);

    @Select("""
            SELECT id, user_id, title, planned_date, start_time, location, estimated_cost, currency, completed
            FROM plan_task
            WHERE id = #{taskId} AND user_id = #{userId} AND is_deleted = 0
            FOR UPDATE
            """)
    PlanTask findForUpdate(@Param("userId") Long userId, @Param("taskId") Long taskId);
}
