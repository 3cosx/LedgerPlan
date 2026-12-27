package cn.cosx.ledgerplan.business.transaction.service;

import cn.cosx.ledgerplan.business.ledger.adapter.LedgerAdapter;
import cn.cosx.ledgerplan.business.transaction.persistence.TransactionRepository;
import cn.cosx.ledgerplan.business.transaction.dto.CategoryStatisticsDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionAndCategoryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionSingleLedgerQueryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionStatisticsDTO;
import cn.cosx.ledgerplan.business.transaction.dto.convert.TransactionBuilder;
import cn.cosx.ledgerplan.business.transaction.dto.vo.TransactionLedgerPageVO;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 按账本查询交易列表和明细。
 */
@Service
@RequiredArgsConstructor
public class TransactionQueryService {

    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;

    private final TransactionRepository transactionRepository;

    private final TransactionBuilder transactionBuilder;

    private final LedgerAdapter ledgerAdapter;

    public TransactionDTO getTransaction(Long userId, Long transactionId) {
        TransactionAndCategoryDTO detail = transactionRepository.getTransactionDetail(userId, transactionId);
        if (detail == null) {
            throw new BizException(CommonErrorCode.NOT_FOUND, "交易不存在");
        }
        return transactionBuilder.buildTransactionAndCategoryDTOList2TransactionDTO(List.of(detail)).get(0);
    }

    public LedgerActivity getLedgerActivity(Long userId, Long ledgerId, LocalDateTime monthStart, LocalDateTime monthEnd) {
        ledgerAdapter.verifyOwner(userId, ledgerId);
        return new LedgerActivity(transactionRepository.getStatistics(ledgerId, monthStart, monthEnd),
                transactionRepository.listCategoryStatistics(ledgerId, monthStart, monthEnd));
    }

    public record LedgerActivity(TransactionStatisticsDTO statistics, List<CategoryStatisticsDTO> categories) {
    }

    public TransactionLedgerPageVO listByLedger(Long userId, TransactionSingleLedgerQueryDTO query) {
        ledgerAdapter.verifyOwner(userId, query.getLedgerId());
        validateQuery(query);
        query.setUserId(userId);
        int size = normalizeSize(query.getSize());
        query.setSize(size + 1);
        List<TransactionAndCategoryDTO> rows = transactionRepository.listLedgerTransactions(query);
        boolean hasMore = rows.size() > size;
        if (hasMore) {
            rows = rows.subList(0, size);
        }
        List<TransactionDTO> items =
                transactionBuilder.buildTransactionAndCategoryDTOList2TransactionDTO(rows);
        return TransactionLedgerPageVO.of(query.getLedgerId(), items, hasMore);
    }

    private void validateQuery(TransactionSingleLedgerQueryDTO query) {
        validateCursor(query);
        if (query.getMinAmount() != null && query.getMaxAmount() != null
                && query.getMinAmount().compareTo(query.getMaxAmount()) > 0) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "最小金额不能大于最大金额");
        }
        if (query.getKeyword() != null) {
            String keyword = query.getKeyword().trim();
            query.setKeyword(keyword.isEmpty() ? null : keyword);
        }
        if (query.getTags() != null) {
            List<String> tags = query.getTags().stream()
                    .filter(tag -> tag != null && !tag.isBlank())
                    .map(String::trim)
                    .distinct()
                    .toList();
            query.setTags(tags.isEmpty() ? null : tags);
        }
    }

    private void validateCursor(TransactionSingleLedgerQueryDTO query) {
        boolean hasTime = query.getLastTransactionTime() != null;
        boolean hasId = query.getLastTransactionId() != null;
        if (hasTime != hasId) {
            throw new BizException(CommonErrorCode.BAD_REQUEST,
                    "游标参数不完整：lastTransactionTime 与 lastTransactionId 必须同时传");
        }
    }

    private int normalizeSize(Integer size) {
        if (size == null || size <= 0) {
            return DEFAULT_PAGE_SIZE;
        }
        return Math.min(size, MAX_PAGE_SIZE);
    }
}
