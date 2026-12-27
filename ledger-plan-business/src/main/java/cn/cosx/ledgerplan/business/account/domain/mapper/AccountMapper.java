package cn.cosx.ledgerplan.business.account.domain.mapper;

import cn.cosx.ledgerplan.business.account.domain.entity.Account;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;

public interface AccountMapper extends BaseMapper<Account> {
    @Select("""
            SELECT a.id, a.ledger_id, a.account_name, a.type, a.is_archived AS archived,
                   COALESCE((SELECT SUM(t.amount) FROM `transaction` t
                       WHERE t.ledger_id = a.ledger_id AND t.destination_account_id = a.id AND t.is_deleted = 0), 0.00)
                   - COALESCE((SELECT SUM(t.amount) FROM `transaction` t
                       WHERE t.ledger_id = a.ledger_id AND t.source_account_id = a.id AND t.is_deleted = 0), 0.00)
                   AS balance
            FROM account a
            WHERE a.ledger_id = #{ledgerId}
            ORDER BY a.is_archived, a.id
            """)
    List<Account> listWithBalances(@Param("ledgerId") Long ledgerId);
}
