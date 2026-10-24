package cn.cosx.ledgerplan.business.ledger.service;

import cn.cosx.ledgerplan.business.category.service.DefaultCategoryInitializer;
import cn.cosx.ledgerplan.business.idempotency.IdempotencyService;
import cn.cosx.ledgerplan.business.ledger.domain.entity.Ledger;
import cn.cosx.ledgerplan.business.ledger.domain.service.LedgerService;
import cn.cosx.ledgerplan.business.ledger.dto.LedgerDTO;
import cn.cosx.ledgerplan.business.ledger.dto.convert.LedgerDtoConvertVo;
import cn.cosx.ledgerplan.business.ledger.dto.convert.LedgerRequestConvertEntity;
import cn.cosx.ledgerplan.business.ledger.dto.request.LedgerCreateRequest;
import cn.cosx.ledgerplan.business.ledger.dto.request.LedgerUpdateRequest;
import cn.cosx.ledgerplan.business.ledger.dto.vo.CategoryStatisticsVO;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerDeleteResultVO;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerListVO;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerStatisticsVO;
import cn.cosx.ledgerplan.business.ledger.dto.vo.LedgerVO;
import cn.cosx.ledgerplan.business.transaction.domain.service.TransactionService;
import cn.cosx.ledgerplan.business.transaction.dto.CategoryStatisticsDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionStatisticsDTO;
import cn.cosx.ledgerplan.common.context.UserContextHolder;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class LedgerAggregateService {

    private static final String WRITE_LOCK_PREFIX = "lock:ledger:write:";
    private static final Duration WRITE_LOCK_TTL = Duration.ofSeconds(10);

    private static final DefaultRedisScript<Long> UNLOCK_SCRIPT = new DefaultRedisScript<>("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            end
            return 0
            """, Long.class);

    private final LedgerService ledgerService;

    private final LedgerDtoConvertVo ledgerDtoConvertVo;
    private final LedgerRequestConvertEntity ledgerRequestConvertEntity;

    private final DefaultCategoryInitializer defaultCategoryInitializer;
    private final TransactionService transactionService;

    private final IdempotencyService idempotencyService;
    private final StringRedisTemplate redisTemplate;
    private final TransactionTemplate transactionTemplate;

    public LedgerListVO getLedgerList() {
        return getLedgerList(currentUserId());
    }

    public LedgerListVO getLedgerList(boolean includeArchived) {
        return getLedgerList(currentUserId(), includeArchived);
    }

    public LedgerListVO getLedgerList(Long userId) {
        return getLedgerList(userId, false);
    }

    public LedgerListVO getLedgerList(Long userId, boolean includeArchived) {
        return ledgerDtoConvertVo.toVo(ledgerService.getLedgerList(userId, includeArchived));
    }

    public LedgerVO getLedger(Long ledgerId) {
        return getLedger(currentUserId(), ledgerId);
    }

    public LedgerVO getLedger(Long userId, Long ledgerId) {
        return ledgerDtoConvertVo.toVo(ledgerService.getLedger(userId, ledgerId));
    }

    public LedgerVO createLedger(LedgerCreateRequest request, String idempotencyToken) {
        return createLedger(currentUserId(), request, idempotencyToken);
    }

    public LedgerVO createLedger(Long userId, LedgerCreateRequest request, String idempotencyToken) {
        idempotencyService.consume(userId, idempotencyToken);
        Ledger ledger = ledgerRequestConvertEntity.toEntity(request);
        ledger.setLedgerName(normalizeName(ledger.getLedgerName()));
        ledger.setCurrency(normalizeCurrency(ledger.getCurrency()));
        return withUserWriteLock(userId, () -> {
            try {
                return transactionTemplate.execute(status -> {
                    LedgerDTO created = ledgerService.createLedger(userId, ledger);
                    defaultCategoryInitializer.initialize(userId, created.getId());
                    return ledgerDtoConvertVo.toVo(created);
                });
            } catch (DuplicateKeyException ex) {
                throw translateDuplicateKey(ex);
            }
        });
    }

    public LedgerVO updateLedger(Long ledgerId, LedgerUpdateRequest request) {
        return updateLedger(currentUserId(), ledgerId, request);
    }

    public LedgerVO updateLedger(Long userId, Long ledgerId, LedgerUpdateRequest request) {
        Ledger changes = ledgerRequestConvertEntity.toEntity(request);
        if (changes.getLedgerName() != null) changes.setLedgerName(normalizeName(changes.getLedgerName()));
        changes.setCurrency(normalizeCurrency(changes.getCurrency()));
        return withUserWriteLock(userId, () -> {
            try {
                return ledgerDtoConvertVo.toVo(ledgerService.updateLedger(userId, ledgerId, changes));
            } catch (DuplicateKeyException ex) {
                throw translateDuplicateKey(ex);
            }
        });
    }

    public LedgerDeleteResultVO deleteLedger(Long ledgerId) {
        return deleteLedger(currentUserId(), ledgerId);
    }    /**
     * 删除账本：有流水且未归档时先归档，归档后才逻辑删除。
     */
    public LedgerDeleteResultVO deleteLedger(Long userId, Long ledgerId) {
        return withUserWriteLock(userId, () -> transactionTemplate.execute(status -> {
            Ledger ledger = ledgerService.getRequiredLedger(userId, ledgerId);
            if (Objects.equals(ledger.getIsDefault(), 1)) {
                throw new BizException(CommonErrorCode.BAD_REQUEST, "默认账本不能删除，请先切换默认账本");
            }
            LedgerDeleteResultVO result = new LedgerDeleteResultVO();
            result.setLedgerId(ledgerId);
            if (!Objects.equals(ledger.getIsArchived(), 1) && transactionService.existsByLedger(ledgerId)) {
                ledgerService.archiveLedger(userId, ledgerId);
                result.setArchived(true);
                return result;
            }
            ledgerService.deleteLedger(userId, ledgerId);
            result.setDeleted(true);
            return result;
        }));
    }

    public LedgerVO archiveLedger(Long userId, Long ledgerId) {
        return withUserWriteLock(userId,
                () -> ledgerDtoConvertVo.toVo(ledgerService.archiveLedger(userId, ledgerId)));
    }

    public LedgerVO archiveLedger(Long ledgerId) {
        return archiveLedger(currentUserId(), ledgerId);
    }

    public LedgerVO unarchiveLedger(Long userId, Long ledgerId) {
        return withUserWriteLock(userId,
                () -> ledgerDtoConvertVo.toVo(ledgerService.unarchiveLedger(userId, ledgerId)));
    }

    public LedgerVO unarchiveLedger(Long ledgerId) {
        return unarchiveLedger(currentUserId(), ledgerId);
    }

    public LedgerVO setDefaultLedger(Long ledgerId) {
        return setDefaultLedger(currentUserId(), ledgerId);
    }

    /**
     * 切换默认账本：同一用户的写操作串行执行，事务内先清旧默认再写新默认。
     */
    public LedgerVO setDefaultLedger(Long userId, Long ledgerId) {
        return withUserWriteLock(userId, () -> {
            Ledger ledger = ledgerService.getRequiredLedger(userId, ledgerId);
            if (Objects.equals(ledger.getIsArchived(), 1)) {
                throw new BizException(CommonErrorCode.BAD_REQUEST, "归档账本不能设为默认账本");
            }
            transactionTemplate.executeWithoutResult(status -> {
                ledgerService.clearDefault(userId);
                ledgerService.markDefault(userId, ledgerId);
            });
            ledger.setIsDefault(1);
            return ledgerDtoConvertVo.toVo(ledger);
        });
    }

    /**
     * 账本统计：累计余额、交易笔数、最近交易时间、本月收支和分类占比。
     */
    public LedgerStatisticsVO getLedgerStatistics(Long ledgerId) {
        return getLedgerStatistics(currentUserId(), ledgerId);
    }

    public LedgerStatisticsVO getLedgerStatistics(Long userId, Long ledgerId) {
        Ledger ledger = ledgerService.getRequiredLedger(userId, ledgerId);
        LocalDateTime monthStart = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        LocalDateTime monthEnd = monthStart.plusMonths(1);
        TransactionStatisticsDTO statistics = transactionService.getStatistics(ledgerId, monthStart);
        List<CategoryStatisticsDTO> categoryStatistics =
                transactionService.listCategoryStatistics(ledgerId, monthStart, monthEnd);

        BigDecimal totalInAmount = statistics == null
                ? nullToZero(ledger.getTotalInAmount()) : nullToZero(statistics.getTotalInAmount());
        BigDecimal totalOutAmount = statistics == null
                ? nullToZero(ledger.getTotalOutAmount()) : nullToZero(statistics.getTotalOutAmount());
        BigDecimal monthInAmount = statistics == null
                ? BigDecimal.ZERO : nullToZero(statistics.getMonthInAmount());
        BigDecimal monthOutAmount = statistics == null
                ? BigDecimal.ZERO : nullToZero(statistics.getMonthOutAmount());

        LedgerStatisticsVO vo = new LedgerStatisticsVO();
        vo.setLedgerId(ledgerId);
        vo.setTotalInAmount(totalInAmount);
        vo.setTotalOutAmount(totalOutAmount);
        vo.setBalance(totalInAmount.subtract(totalOutAmount));
        vo.setTransactionCount(statistics == null || statistics.getTransactionCount() == null
                ? 0L : statistics.getTransactionCount());
        vo.setLastTransactionTime(statistics == null ? null : statistics.getLastTransactionTime());
        vo.setMonthInAmount(monthInAmount);
        vo.setMonthOutAmount(monthOutAmount);
        vo.setMonthBalance(monthInAmount.subtract(monthOutAmount));
        vo.setMonthCategories(buildCategoryStatistics(categoryStatistics, monthInAmount, monthOutAmount));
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

    /**
     * 同一用户的账本写操作串行化：名称唯一校验和「首个账本设为默认」都是 check-then-act，
     * 仅靠数据库查询无法防止并发穿透，这里用 Redis 锁兜住，多实例同样有效。
     */
    private <T> T withUserWriteLock(Long userId, Supplier<T> action) {
        String lockKey = WRITE_LOCK_PREFIX + userId;
        String lockValue = UUID.randomUUID().toString();
        Boolean locked = redisTemplate.opsForValue().setIfAbsent(lockKey, lockValue, WRITE_LOCK_TTL);
        if (!Boolean.TRUE.equals(locked)) {
            throw new BizException(CommonErrorCode.BAD_REQUEST, "操作过于频繁，请稍后重试");
        }
        try {
            return action.get();
        } finally {
            redisTemplate.execute(UNLOCK_SCRIPT, List.of(lockKey), lockValue);
        }
    }

    private BizException translateDuplicateKey(DuplicateKeyException ex) {
        Throwable cause = ex.getMostSpecificCause();
        String message = cause == null ? null : cause.getMessage();
        if (message != null && message.contains("uk_ledger_user_default")) {
            return new BizException(CommonErrorCode.BAD_REQUEST, "默认账本已存在");
        }
        return new BizException(CommonErrorCode.BAD_REQUEST, "账本名称已存在");
    }

    private Long currentUserId() {
        Long userId = UserContextHolder.getRequired().userId();
        if (userId == null) throw new BizException(CommonErrorCode.UNAUTHORIZED, "请先登录");
        return userId;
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
