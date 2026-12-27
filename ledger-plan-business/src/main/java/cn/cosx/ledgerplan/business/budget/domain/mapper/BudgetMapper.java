package cn.cosx.ledgerplan.business.budget.domain.mapper;

import cn.cosx.ledgerplan.business.budget.dto.vo.CategoryBudgetVO;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface BudgetMapper {
    @Select("""
            SELECT b.category_id, c.parent_id, c.category_name, b.limit_amount,
                   COALESCE(SUM(t.amount), 0.00) AS spent_amount
            FROM monthly_category_budget b
            JOIN category c ON c.id = b.category_id AND c.ledger_id = b.ledger_id
                AND c.is_deleted = 0 AND c.type = 2
            LEFT JOIN `transaction` t ON t.ledger_id = b.ledger_id AND t.category_id = b.category_id
                AND t.type = 2 AND t.is_deleted = 0
                AND t.transaction_time >= #{monthStart} AND t.transaction_time < #{monthEnd}
            WHERE b.ledger_id = #{ledgerId} AND b.budget_month = #{monthStart}
            GROUP BY b.category_id, c.parent_id, c.category_name, c.sort, b.limit_amount
            ORDER BY c.parent_id, c.sort, b.category_id
            """)
    List<CategoryBudgetVO> listProgress(@Param("ledgerId") Long ledgerId,
                                        @Param("monthStart") LocalDate monthStart,
                                        @Param("monthEnd") LocalDate monthEnd);

    @Insert("""
            INSERT INTO monthly_category_budget (ledger_id, budget_month, category_id, limit_amount)
            VALUES (#{ledgerId}, #{monthStart}, #{categoryId}, #{limitAmount})
            ON DUPLICATE KEY UPDATE limit_amount = #{limitAmount}
            """)
    void saveLimit(@Param("ledgerId") Long ledgerId, @Param("monthStart") LocalDate monthStart,
                   @Param("categoryId") Long categoryId, @Param("limitAmount") BigDecimal limitAmount);

    @Delete("""
            DELETE FROM monthly_category_budget
            WHERE ledger_id = #{ledgerId} AND budget_month = #{monthStart} AND category_id = #{categoryId}
            """)
    void deleteLimit(@Param("ledgerId") Long ledgerId, @Param("monthStart") LocalDate monthStart,
                     @Param("categoryId") Long categoryId);
}
