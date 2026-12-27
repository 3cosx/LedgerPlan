package cn.cosx.ledgerplan.business.bookkeeping.service;

import cn.cosx.ledgerplan.business.category.service.DefaultCategoryInitializer;
import cn.cosx.ledgerplan.business.ledger.domain.entity.Ledger;
import cn.cosx.ledgerplan.business.ledger.domain.service.LedgerService;
import cn.cosx.ledgerplan.business.ledger.dto.LedgerDTO;
import cn.cosx.ledgerplan.business.ledger.dto.convert.LedgerDtoConvertVo;
import cn.cosx.ledgerplan.business.ledger.dto.convert.LedgerRequestConvertEntity;
import cn.cosx.ledgerplan.business.ledger.dto.request.LedgerCreateRequest;
import cn.cosx.ledgerplan.business.ledger.dto.request.LedgerUpdateRequest;
import cn.cosx.ledgerplan.business.ledger.dto.vo.CategoryStatisticsVO;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerListVO;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerStatisticsVO;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerVO;
import cn.cosx.ledgerplan.business.transaction.dto.CategoryStatisticsDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionSingleLedgerQueryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionStatisticsDTO;
import cn.cosx.ledgerplan.business.transaction.dto.vo.TransactionLedgerPageVO;
import cn.cosx.ledgerplan.business.transaction.service.TransactionQueryService;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class LedgerAggregateService {

    private final LedgerService ledgerService;

    private final LedgerDtoConvertVo ledgerDtoConvertVo;
    private final LedgerRequestConvertEntity ledgerRequestConvertEntity;

    private final DefaultCategoryInitializer defaultCategoryInitializer;
    private final TransactionQueryService transactionQueryService;

    private final TransactionTemplate transactionTemplate;

    public LedgerVO getOrCreateLedger(Long userId) {
        return getOrCreateLedger(userId, null);
    }

    public LedgerListVO getLedgerList(Long userId) {
        LedgerListVO result = new LedgerListVO();
        result.setLedgers(List.of(getOrCreateLedger(userId)));
        return result;
    }

    public LedgerVO getLedger(Long userId, Long ledgerId) {
        return ledgerDtoConvertVo.toVo(ledgerService.getLedger(userId, ledgerId));
    }

    public LedgerVO createLedger(Long userId, LedgerCreateRequest request) {
        return getOrCreateLedger(userId, request);
    }

    private LedgerVO getOrCreateLedger(Long userId, LedgerCreateRequest request) {
        if (userId == null) {
            throw new BizException(CommonErrorCode.UNAUTHORIZED, "请先登录");
        }
        LedgerDTO existing = ledgerService.findLedger(userId);
        if (existing != null) {
            return ledgerDtoConvertVo.toVo(existing);
        }

        Ledger ledger = request == null ? new Ledger() : ledgerRequestConvertEntity.toEntity(request);
        ledger.setLedgerName(request == null ? "我的账本" : normalizeName(ledger.getLedgerName()));
        ledger.setCurrency(normalizeCurrency(ledger.getCurrency()));
        try {
            return transactionTemplate.execute(status -> {
                LedgerDTO created = ledgerService.createLedger(userId, ledger);
                defaultCategoryInitializer.initialize(userId, created.getId());
                return ledgerDtoConvertVo.toVo(created);
            });
        } catch (DuplicateKeyException ex) {
            LedgerDTO concurrentLedger = ledgerService.findLedger(userId);
            if (concurrentLedger == null) {
                throw ex;
            }
            return ledgerDtoConvertVo.toVo(concurrentLedger);
        }
    }

    public LedgerVO updateLedger(Long userId, Long ledgerId, LedgerUpdateRequest request) {
        Ledger changes = ledgerRequestConvertEntity.toEntity(request);
        if (changes.getLedgerName() != null) {
            changes.setLedgerName(normalizeName(changes.getLedgerName()));
        }
        changes.setCurrency(normalizeCurrency(changes.getCurrency()));
        return transactionTemplate.execute(status ->
                ledgerDtoConvertVo.toVo(ledgerService.updateLedger(userId, ledgerId, changes)));
    }

    public TransactionLedgerPageVO listTransactions(Long userId, TransactionSingleLedgerQueryDTO query) {
        if (query.getLedgerId() == null) {
            Long ledgerId = ledgerService.findLedgerId(userId);
            if (ledgerId == null) {
                ledgerId = getOrCreateLedger(userId).getId();
            }
            query.setLedgerId(ledgerId);
        }
        return transactionQueryService.listByLedger(userId, query);
    }

    /**
     * 账本统计：累计余额、交易笔数、最近交易时间、本月收支和分类占比。
     */
    @Transactional(readOnly = true)
    public LedgerStatisticsVO getLedgerStatistics(Long userId, Long ledgerId) {
        LocalDateTime monthStart = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        LocalDateTime monthEnd = monthStart.plusMonths(1);
        var activity = transactionQueryService.getLedgerActivity(userId, ledgerId, monthStart, monthEnd);
        TransactionStatisticsDTO statistics = activity.statistics();

        BigDecimal totalInAmount = statistics.getTotalInAmount();
        BigDecimal totalOutAmount = statistics.getTotalOutAmount();
        BigDecimal monthInAmount = statistics.getMonthInAmount();
        BigDecimal monthOutAmount = statistics.getMonthOutAmount();

        LedgerStatisticsVO vo = new LedgerStatisticsVO();
        vo.setLedgerId(ledgerId);
        vo.setTotalInAmount(totalInAmount);
        vo.setTotalOutAmount(totalOutAmount);
        vo.setBalance(totalInAmount.subtract(totalOutAmount));
        vo.setTransactionCount(statistics.getTransactionCount());
        vo.setLastTransactionTime(statistics.getLastTransactionTime());
        vo.setMonthInAmount(monthInAmount);
        vo.setMonthOutAmount(monthOutAmount);
        vo.setMonthBalance(monthInAmount.subtract(monthOutAmount));
        vo.setMonthCategories(buildCategoryStatistics(activity.categories(), monthInAmount, monthOutAmount));
        return vo;
    }

    private List<CategoryStatisticsVO> buildCategoryStatistics(List<CategoryStatisticsDTO> rows,
                                                               BigDecimal monthInAmount,
                                                               BigDecimal monthOutAmount) {
        if (rows == null || rows.isEmpty()) {
            return List.of();
        }
        List<CategoryStatisticsVO> result = new ArrayList<>(rows.size());
        for (CategoryStatisticsDTO row : rows) {
            BigDecimal base = Objects.equals(row.getType(), 1) ? monthInAmount : monthOutAmount;
            BigDecimal amount = nullToZero(row.getAmount());
            CategoryStatisticsVO vo = new CategoryStatisticsVO();
            vo.setType(row.getType());
            vo.setCategoryId(row.getCategoryId());
            vo.setCategoryName(row.getCategoryName());
            vo.setAmount(amount);
            vo.setPercentage(base.signum() == 0
                    ? BigDecimal.ZERO
                    : amount.multiply(BigDecimal.valueOf(100)).divide(base, 2, RoundingMode.HALF_UP));
            result.add(vo);
        }
        return result;
    }

    private BigDecimal nullToZero(BigDecimal value) {
        return value == null ? BigDecimal.ZERO : value;
    }

    private String normalizeName(String name) {
        if (name == null || name.isBlank()) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "账本名称不能为空");
        }
        return name.trim();
    }

    private String normalizeCurrency(String currency) {
        if (currency == null) return null;
        if (currency.isBlank()) throw new BizException(CommonErrorCode.BAD_REQUEST, "货币不能为空");
        return currency.trim();
    }
}
