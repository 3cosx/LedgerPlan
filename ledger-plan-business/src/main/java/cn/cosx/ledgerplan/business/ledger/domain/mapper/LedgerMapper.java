package cn.cosx.ledgerplan.business.ledger.domain.mapper;

import cn.cosx.ledgerplan.business.ledger.domain.entity.Ledger;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface LedgerMapper extends BaseMapper<Ledger> {
    @Select("""
            <script>
            SELECT l.*,
                   COALESCE((SELECT SUM(t.amount) FROM `transaction` t
                       WHERE t.ledger_id = l.id AND t.is_deleted = 0 AND t.type = 1), 0.00) AS total_in_amount,
                   COALESCE((SELECT SUM(t.amount) FROM `transaction` t
                       WHERE t.ledger_id = l.id AND t.is_deleted = 0 AND t.type = 2), 0.00) AS total_out_amount
            FROM ledger l
            WHERE l.user_id = #{userId}
            <if test="ledgerId != null">AND l.id = #{ledgerId}</if>
            </script>
            """)
    Ledger findWithAmounts(@Param("userId") Long userId, @Param("ledgerId") Long ledgerId);

    @Select("""
            SELECT EXISTS(SELECT 1 FROM `transaction` WHERE ledger_id = #{ledgerId} AND is_deleted = 0)
                OR EXISTS(SELECT 1 FROM monthly_category_budget WHERE ledger_id = #{ledgerId})
            """)
    boolean hasFinancialRecords(@Param("ledgerId") Long ledgerId);
}
