package cn.cosx.ledgerplan.business.transaction.domain.service;

import cn.cosx.ledgerplan.business.transaction.domain.entity.Transaction;
import cn.cosx.ledgerplan.business.transaction.domain.mapper.TransactionMapper;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionAndCategoryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionSingleLedgerQueryDTO;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class TransactionService extends ServiceImpl<TransactionMapper, Transaction> {

    public List<TransactionAndCategoryDTO> listLedgerTransactions(TransactionSingleLedgerQueryDTO transactionSingleLedgerQueryDTO) {
        return baseMapper.listLedgerTransactions(transactionSingleLedgerQueryDTO);
    }
}
