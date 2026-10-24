package cn.cosx.ledgerplan.business.ledger.domain.mapper;

import cn.cosx.ledgerplan.business.ledger.domain.entity.Ledger;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

public interface LedgerMapper extends BaseMapper<Ledger> {

    /**
     * 原子累加账本金额，避免「读-改-写」在并发记账时冲突。
     *
     * @param delta 正数累加，负数冲回
     * @return 影响行数，0 表示账本不存在或不属于该用户
     */
    @Update("""
            UPDATE ledger
            SET total_in_amount = CASE
                    WHEN #{type} = 1 THEN COALESCE(total_in_amount, 0) + #{delta}
                    ELSE total_in_amount
                END,
                total_out_amount = CASE
                    WHEN #{type} = 2 THEN COALESCE(total_out_amount, 0) + #{delta}
                    ELSE total_out_amount
                END,
                version = COALESCE(version, 0) + 1,
                update_by = #{userId},
                updated_at = NOW()
            WHERE id = #{ledgerId}
              AND user_id = #{userId}
              AND is_deleted = 0
              AND is_archived = 0
            """)
    int adjustAmount(@Param("userId") Long userId,
                     @Param("ledgerId") Long ledgerId,
                     @Param("type") Integer type,
                     @Param("delta") BigDecimal delta);
}
