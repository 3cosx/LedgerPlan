package cn.cosx.ledgerplan.business.transaction.persistence;


import cn.cosx.ledgerplan.business.transaction.dto.CategoryStatisticsDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionAndCategoryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionSingleLedgerQueryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionStatisticsDTO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TransactionMapper extends BaseMapper<TransactionRow> {
    List<TransactionAndCategoryDTO> listLedgerTransactions(TransactionSingleLedgerQueryDTO transactionSingleLedgerQueryDTO);

    TransactionAndCategoryDTO getTransactionDetail(@Param("userId") Long userId,
                                                   @Param("transactionId") Long transactionId);

    TransactionRow getIncludingDeleted(@Param("userId") Long userId,
                                       @Param("transactionId") Long transactionId);

    TransactionStatisticsDTO getStatistics(@Param("ledgerId") Long ledgerId,
                                            @Param("monthStart") LocalDateTime monthStart,
                                            @Param("monthEnd") LocalDateTime monthEnd);

    List<CategoryStatisticsDTO> listCategoryStatistics(@Param("ledgerId") Long ledgerId,
                                                       @Param("monthStart") LocalDateTime monthStart,
                                                       @Param("monthEnd") LocalDateTime monthEnd);
}
