package cn.cosx.ledgerplan.business.transaction.service;

import cn.cosx.ledgerplan.business.idempotency.IdempotencyService;
import cn.cosx.ledgerplan.business.ledger.adapter.LedgerAdapter;
import cn.cosx.ledgerplan.business.transaction.domain.service.TransactionService;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionAndCategoryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionCreateDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionSingleLedgerQueryDTO;
import cn.cosx.ledgerplan.business.transaction.dto.TransactionUpdateDTO;
import cn.cosx.ledgerplan.business.transaction.dto.convert.TransactionBuilder;
import cn.cosx.ledgerplan.business.transaction.dto.convert.TransactionConvertor;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionCreateRequest;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionQueryRequest;
import cn.cosx.ledgerplan.business.transaction.dto.request.TransactionUpdateRequest;
import cn.cosx.ledgerplan.business.transaction.dto.vo.TransactionLedgerPageVO;
import cn.cosx.ledgerplan.business.transaction.dto.vo.TransactionResponse;
import cn.cosx.ledgerplan.common.context.UserContextHolder;
import cn.cosx.ledgerplan.common.exception.BizException;
import cn.cosx.ledgerplan.common.tool.CommonErrorCode;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;
import org.springframework.util.CollectionUtils;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executor;
import java.util.concurrent.RejectedExecutionException;
import java.util.concurrent.TimeUnit;

/**
 * 交易的读写用例：按账本批量查流水、记一笔流水。
 */
@Service
public class TransactionAggregateService {

    private static final int MAX_LEDGERS_PER_REQUEST = 20;
    private static final int DEFAULT_PAGE_SIZE = 20;
    private static final int MAX_PAGE_SIZE = 100;
    private static final long QUERY_TIMEOUT_SECONDS = 3;

    private final TransactionService transactionService;

    private final TransactionBuilder transactionBuilder;

    private final TransactionWriteManager transactionWriteManager;

    private final IdempotencyService idempotencyService;

    private final LedgerAdapter ledgerAdapter;

    private final Executor ledgerPlanTaskExecutor;

    public TransactionAggregateService(TransactionService transactionService,
                                       TransactionBuilder transactionBuilder,
                                       TransactionWriteManager transactionWriteManager,
                                       IdempotencyService idempotencyService,
                                       LedgerAdapter ledgerAdapter,
                                       @Qualifier("ledgerPlanTaskExecutor") Executor ledgerPlanTaskExecutor) {
        this.transactionService = transactionService;
        this.transactionBuilder = transactionBuilder;
        this.transactionWriteManager = transactionWriteManager;
        this.idempotencyService = idempotencyService;
        this.ledgerAdapter = ledgerAdapter;
        this.ledgerPlanTaskExecutor = ledgerPlanTaskExecutor;
    }

    /**
     * 按账本批量查流水。不传账本时只查默认账本，用于首屏；其它账本由前端按需再查。
     */
    public List<TransactionLedgerPageVO> listTransactionByLeger(TransactionQueryRequest request) {
        return listTransactionByLeger(UserContextHolder.getRequired().userId(), request);
    }

    public List<TransactionLedgerPageVO> listTransactionByLeger(Long userId, TransactionQueryRequest request) {
        List<TransactionQueryRequest.TransactionQuery> queries = request.getTransactions();
        if (queries != null && queries.size() > MAX_LEDGERS_PER_REQUEST) {
            throw new BizException(CommonErrorCode.BAD_REQUEST,
                    "单次最多查询 " + MAX_LEDGERS_PER_REQUEST + " 个账本");
        }

        if (CollectionUtils.isEmpty(queries)) {
            return listDefaultLedger(userId);
        }
        queries.forEach(this::validateQuery);

        // 单账本直接在请求线程执行，不占用并行线程池。
        if (queries.size() == 1) {
            return List.of(listByLedger(queries.get(0), userId));
        }

        return listLedgersInParallel(queries, userId);
    }

    private List<TransactionLedgerPageVO> listDefaultLedger(Long userId) {
        Long defaultLedgerId = ledgerAdapter.findDefaultLedgerId(userId);
        if (defaultLedgerId == null) {
            return List.of();
        }
        TransactionQueryRequest.TransactionQuery query = new TransactionQueryRequest.TransactionQuery();
        query.setLedgerId(defaultLedgerId);
        return List.of(listByLedger(query, userId));
    }

    private List<TransactionLedgerPageVO> listLedgersInParallel(List<TransactionQueryRequest.TransactionQuery> queries,
                                                                Long userId) {
        List<CompletableFuture<TransactionLedgerPageVO>> futures;
        try {
            futures = queries.stream()
                    .map(query -> CompletableFuture.supplyAsync(
                            () -> listByLedger(query, userId), ledgerPlanTaskExecutor))
                    .toList();
        } catch (RejectedExecutionException ex) {
            throw new BizException(CommonErrorCode.INTERNAL_ERROR, "系统繁忙，请稍后重试");
        }

        // 必须先创建全部任务再统一等待，否则流式 join 会退化成串行查询。
        try {
            CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new))
                    .orTimeout(QUERY_TIMEOUT_SECONDS, TimeUnit.SECONDS)
                    .join();
        } catch (CompletionException ex) {
            futures.forEach(future -> future.cancel(true));
            throw unwrapFailure(ex);
        }

        return futures.stream().map(CompletableFuture::join).toList();
    }

    public TransactionResponse createTransaction(TransactionCreateRequest request, String idempotencyToken) {
        return createTransaction(UserContextHolder.getRequired().userId(), request, idempotencyToken);
    }

    public TransactionResponse createTransaction(Long userId, TransactionCreateRequest request,
                                                 String idempotencyToken) {
        idempotencyService.consume(userId, idempotencyToken);
        TransactionCreateDTO transactionCreateDTO = TransactionConvertor.INSTANCE.transactionCreate2Dto(request);
        return transactionWriteManager.create(userId, transactionCreateDTO);
    }

    public TransactionResponse updateTransaction(TransactionUpdateRequest request) {
        return updateTransaction(UserContextHolder.getRequired().userId(), request);
    }

    public TransactionResponse updateTransaction(Long userId, TransactionUpdateRequest request) {
        TransactionUpdateDTO transactionUpdateDTO = TransactionConvertor.INSTANCE.transactionUpdate2Dto(request);
        return transactionWriteManager.update(userId, transactionUpdateDTO);
    }

    public void deleteTransaction(Long userId, Long transactionId) {
        transactionWriteManager.delete(userId, transactionId);
    }

    public TransactionDTO getTransaction(Long userId, Long transactionId) {
        TransactionAndCategoryDTO detail = transactionService.getTransactionDetail(userId, transactionId);
        if (detail == null) {
            throw new BizException(CommonErrorCode.NOT_FOUND, "交易不存在");
        }
        return transactionBuilder.buildTransactionAndCategoryDTOList2TransactionDTO(List.of(detail)).get(0);
    }

    private TransactionLedgerPageVO listByLedger(TransactionQueryRequest.TransactionQuery query, Long userId) {
        TransactionSingleLedgerQueryDTO queryDTO = TransactionConvertor.INSTANCE.transactionQuery2Dto(query);
        queryDTO.setUserId(userId);
        int size = normalizeSize(queryDTO.getSize());
        queryDTO.setSize(size + 1);
        List<TransactionAndCategoryDTO> rows = transactionService.listLedgerTransactions(queryDTO);
        boolean hasMore = rows.size() > size;
        if (hasMore) {
            rows = rows.subList(0, size);
        }
        List<TransactionDTO> items =
                transactionBuilder.buildTransactionAndCategoryDTOList2TransactionDTO(rows);
        return TransactionLedgerPageVO.of(query.getLedgerId(), items, hasMore);
    }

    private void validateQuery(TransactionQueryRequest.TransactionQuery query) {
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

    private void validateCursor(TransactionQueryRequest.TransactionQuery query) {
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

    private BizException unwrapFailure(Throwable throwable) {
        Throwable cause = throwable;
        while ((cause instanceof CompletionException || cause instanceof ExecutionException)
                && cause.getCause() != null) {
            cause = cause.getCause();
        }
        if (cause instanceof BizException bizException) {
            return bizException;
        }
        return new BizException(CommonErrorCode.INTERNAL_ERROR, "查询失败，请稍后重试");
    }
}
