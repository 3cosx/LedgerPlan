package cn.cosx.ledgerplan.business.category.domain.mapper;

import cn.cosx.ledgerplan.business.category.domain.entity.Category;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

public interface CategoryMapper extends BaseMapper<Category> {
    @Select("""
            SELECT EXISTS (SELECT 1 FROM `transaction`
                WHERE ledger_id = #{ledgerId} AND category_id = #{categoryId} AND is_deleted = 0)
            """)
    boolean hasActiveTransactions(@Param("ledgerId") Long ledgerId, @Param("categoryId") Long categoryId);
}
