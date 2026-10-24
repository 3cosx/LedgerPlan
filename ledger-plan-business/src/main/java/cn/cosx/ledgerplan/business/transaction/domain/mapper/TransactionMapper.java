package cn.cosx.ledgerplan.business.transaction.domain.mapper;


import cn.cosx.ledgerplan.business.transaction.domain.entity.Transaction;
import cn.cosx.ledgerplan.business.transaction.dto.CategoryStatisticsDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionAndCategoryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionSingleLedgerQueryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionStatisticsDTO;
import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import org.apache.ibatis.annotations.Param;

import java.time.LocalDateTime;
import java.util.List;

public interface TransactionMapper extends BaseMapper<Transaction> {
    List<TransactionAndCategoryDTO> listLedgerTransactions(TransactionSingleLedgerQueryDTO transactionSingleLedgerQueryDTO);

    TransactionAndCategoryDTO getTransactionDetail(@Param("userId") Long userId,
                                                   @Param("transactionId") Long transactionId);

    Transaction getIncludingDeleted(@Param("userId") Long userId,
                                    @Param("transactionId") Long transactionId);

    TransactionStatisticsDTO getStatistics(@Param("ledgerId") Long ledgerId,
                                           @Param("monthStart") LocalDateTime monthStart);

    List<CategoryStatisticsDTO> listCategoryStatistics(@Param("ledgerId") Long ledgerId,
                                                       @Param("monthStart") LocalDateTime monthStart,
                                                       @Param("monthEnd") LocalDateTime monthEnd);
}
