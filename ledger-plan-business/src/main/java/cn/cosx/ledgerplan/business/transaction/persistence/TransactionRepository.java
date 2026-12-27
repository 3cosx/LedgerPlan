package cn.cosx.ledgerplan.business.transaction.persistence;

import cn.cosx.ledgerplan.business.transaction.dto.CategoryStatisticsDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionAndCategoryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionSingleLedgerQueryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionStatisticsDTO;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

@Service
public class TransactionRepository extends ServiceImpl<TransactionMapper, TransactionRow> {

    public List<TransactionAndCategoryDTO> listLedgerTransactions(TransactionSingleLedgerQueryDTO transactionSingleLedgerQueryDTO) {
        return baseMapper.listLedgerTransactions(transactionSingleLedgerQueryDTO);
    }

    public TransactionAndCategoryDTO getTransactionDetail(Long userId, Long transactionId) {
        return baseMapper.getTransactionDetail(userId, transactionId);
    }

    /**
     * 连已逻辑删除的流水一起查，用于删除幂等判断；只返回属于该用户账本的记录。
     */
    public TransactionRow getIncludingDeleted(Long userId, Long transactionId) {
        return baseMapper.getIncludingDeleted(userId, transactionId);
    }

    public TransactionStatisticsDTO getStatistics(Long ledgerId, LocalDateTime monthStart, LocalDateTime monthEnd) {
        return baseMapper.getStatistics(ledgerId, monthStart, monthEnd);
    }

    public List<CategoryStatisticsDTO> listCategoryStatistics(Long ledgerId, LocalDateTime monthStart,
                                                              LocalDateTime monthEnd) {
        return baseMapper.listCategoryStatistics(ledgerId, monthStart, monthEnd);
    }
}
